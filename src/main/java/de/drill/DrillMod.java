package de.drill;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public class DrillMod implements ModInitializer {
	private static final ResourceKey<Enchantment> DRILL = ResourceKey.create(
			Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("drill", "drill"));

	/** Nachbarblöcke bis zu dieser Härte gehen immer mit (Erze, Deepslate), härtere nur, wenn der Zielblock so hart ist. */
	private static final float HARDNESS_LIMIT = 5.0F;
	/** Level-Event "Block zerstört": Partikel und Sound. */
	private static final int BLOCK_BREAK_EVENT = 2001;

	/** Zuletzt angeschlagene Blockseite pro Spieler. */
	private final Map<UUID, Hit> lastHits = new HashMap<>();
	/** Erst am Tick-Ende abbauen, damit der mittlere Block vorher fertig ist (Drops, Haltbarkeit). */
	private final List<Job> jobs = new ArrayList<>();
	/** Verhindert, dass die zusätzlich abgebauten Blöcke selbst wieder 3x3 auslösen. */
	private boolean drilling;

	private record Hit(BlockPos pos, Direction face) { }

	private record Job(ServerPlayer player, ServerLevel level, BlockPos center, Direction face, float hardness) { }

	@Override
	public void onInitialize() {
		AttackBlockCallback.EVENT.register((player, level, hand, pos, face) -> {
			if (!level.isClientSide()) {
				lastHits.put(player.getUUID(), new Hit(pos.immutable(), face));
			}
			return InteractionResult.PASS;
		});

		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
			if (drilling || !(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
				return;
			}
			if (serverPlayer.isShiftKeyDown() || !hasDrill(serverPlayer.getMainHandItem())) {
				return;
			}
			if (blockEntity != null || !state.is(BlockTags.MINEABLE_WITH_PICKAXE)) {
				return;
			}
			jobs.add(new Job(serverPlayer, serverLevel, pos.immutable(), faceFor(serverPlayer, pos),
					state.getDestroySpeed(level, pos)));
		});

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (jobs.isEmpty()) {
				return;
			}
			List<Job> current = new ArrayList<>(jobs);
			jobs.clear();
			current.forEach(this::drill);
		});
	}

	private Direction faceFor(ServerPlayer player, BlockPos pos) {
		Hit hit = lastHits.get(player.getUUID());
		if (hit != null && hit.pos().equals(pos)) {
			return hit.face();
		}
		if (Math.abs(player.getXRot()) > 45.0F) {
			return Direction.UP;
		}
		return player.getDirection();
	}

	private void drill(Job job) {
		ServerPlayer player = job.player();
		if (player.isRemoved() || player.level() != job.level()) {
			return;
		}

		drilling = true;
		try {
			boolean brokeAny = false;
			for (int a = -1; a <= 1; a++) {
				for (int b = -1; b <= 1; b++) {
					if (a == 0 && b == 0) {
						continue;
					}
					// Werkzeug kann mitten im 3x3 kaputtgehen
					if (!hasDrill(player.getMainHandItem())) {
						return;
					}
					BlockPos target = switch (job.face().getAxis()) {
						case X -> job.center().offset(0, a, b);
						case Y -> job.center().offset(a, 0, b);
						case Z -> job.center().offset(a, b, 0);
					};
					if (canDrill(job, target)) {
						brokeAny |= player.gameMode.destroyBlock(target);
					}
				}
			}
			if (brokeAny) {
				job.level().levelEvent(BLOCK_BREAK_EVENT, job.center(),
						Block.getId(Blocks.AMETHYST_BLOCK.defaultBlockState()));
			}
		} finally {
			drilling = false;
		}
	}

	private static boolean canDrill(Job job, BlockPos pos) {
		BlockState state = job.level().getBlockState(pos);
		if (!state.is(BlockTags.MINEABLE_WITH_PICKAXE) || state.hasBlockEntity()) {
			return false;
		}
		float hardness = state.getDestroySpeed(job.level(), pos);
		if (hardness < 0 || hardness > Math.max(job.hardness(), HARDNESS_LIMIT)) {
			return false;
		}
		// Spawnschutz, Weltgrenze und Werkzeugstufe beachten
		return job.level().mayInteract(job.player(), pos) && job.player().hasCorrectToolForDrops(state);
	}

	private static boolean hasDrill(ItemStack stack) {
		for (Holder<Enchantment> enchantment : stack.getEnchantments().keySet()) {
			if (enchantment.is(DRILL)) {
				return true;
			}
		}
		return false;
	}
}
