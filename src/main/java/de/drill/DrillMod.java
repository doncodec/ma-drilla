package de.drill;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.MixinEnvironment;

public class DrillMod implements ModInitializer {
	private static final ResourceKey<Enchantment> DRILL = ResourceKey.create(
			Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("drill", "drill"));

	/** Nachbarblöcke bis zu dieser Härte gehen immer mit (Erze, Deepslate), härtere nur, wenn der Zielblock so hart ist. */
	private static final float HARDNESS_LIMIT = 5.0F;
	private static final SoundEvent BREAK_SOUND = SoundEvent.createVariableRangeEvent(
			Identifier.withDefaultNamespace("block.amethyst_block.break"));
	private static final DustParticleOptions OUTLINE = new DustParticleOptions(0xB46EF0, 0.8F);
	private static final Identifier EFFICIENCY_BOOST = Identifier.fromNamespaceAndPath("drill", "efficiency_boost");
	/** Partikel pro Blockkante. */
	private static final int POINTS_PER_BLOCK = 5;

	/** Zuletzt angeschlagene Blockseite pro Spieler. */
	private final Map<UUID, Hit> lastHits = new HashMap<>();
	/** Erst am Tick-Ende abbauen, damit der mittlere Block vorher fertig ist (Drops, Haltbarkeit). */
	private final List<Job> jobs = new ArrayList<>();
	/** Gesetzt, während die Nachbarblöcke abgebaut werden: kein neues 3x3 und keine Haltbarkeit. */
	public static boolean drilling;
	/** Wird gesetzt, wenn für den aktuellen Loot-Wurf Fortune angehoben wurde. */
	public static boolean fortuneBoosted;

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

		// Nur im Build-Test: lädt alle Mixin-Ziele, damit kaputte Mixins sofort auffallen
		if (System.getenv("DRILL_AUDIT") != null) {
			ServerLifecycleEvents.SERVER_STARTED.register(server -> {
				MixinEnvironment.getCurrentEnvironment().audit();
				System.out.println("DRILL_AUDIT_OK");
			});
		}

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			server.getPlayerList().getPlayers().forEach(DrillMod::updateEfficiency);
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
			return player.getXRot() > 0 ? Direction.UP : Direction.DOWN;
		}
		return player.getDirection().getOpposite();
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
				job.level().playSound(null, job.center(), BREAK_SOUND, SoundSource.BLOCKS, 1.0F, 1.0F);
				drawOutline(job);
			}
		} finally {
			drilling = false;
		}
	}

	/** Quadratischer Rahmen um die Außenkante des 3x3, auf der angeschlagenen Seite. */
	private static void drawOutline(Job job) {
		int steps = 3 * POINTS_PER_BLOCK;
		for (int i = 0; i < steps; i++) {
			// läuft von -1.5 bis +1.5 relativ zur Mitte, jede Ecke genau einmal
			double t = -1.5 + (double) i / POINTS_PER_BLOCK;
			dust(job, t, -1.5);
			dust(job, 1.5, t);
			dust(job, -t, 1.5);
			dust(job, -1.5, -t);
		}
	}

	private static void dust(Job job, double a, double b) {
		Direction face = job.face();
		// knapp vor der abgebauten Fläche, damit nichts in Blöcken verschwindet
		double x = job.center().getX() + 0.5 + face.getStepX() * 0.55;
		double y = job.center().getY() + 0.5 + face.getStepY() * 0.55;
		double z = job.center().getZ() + 0.5 + face.getStepZ() * 0.55;
		switch (face.getAxis()) {
			case X -> { y += a; z += b; }
			case Y -> { x += a; z += b; }
			case Z -> { x += a; y += b; }
		}
		job.level().sendParticles(OUTLINE, x, y, z, 1, 0.0, 0.0, 0.0, 0.0);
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

	public static boolean hasDrill(DataComponentGetter item) {
		return enchantmentLevel(item, DRILL) > 0;
	}

	public static int enchantmentLevel(DataComponentGetter item, ResourceKey<Enchantment> key) {
		ItemEnchantments enchantments = item.get(DataComponents.ENCHANTMENTS);
		if (enchantments == null) {
			return 0;
		}
		for (Holder<Enchantment> enchantment : enchantments.keySet()) {
			if (enchantment.is(key)) {
				return enchantments.getLevel(enchantment);
			}
		}
		return 0;
	}

	/** Efficiency wirkt ein Level höher: Vanilla gibt n²+1, also kommen für n+1 noch 2n+1 dazu. */
	private static void updateEfficiency(ServerPlayer player) {
		AttributeInstance attribute = player.getAttribute(Attributes.MINING_EFFICIENCY);
		if (attribute == null) {
			return;
		}
		ItemStack stack = player.getMainHandItem();
		int level = hasDrill(stack) ? enchantmentLevel(stack, Enchantments.EFFICIENCY) : 0;
		if (level > 0) {
			attribute.addOrUpdateTransientModifier(new AttributeModifier(
					EFFICIENCY_BOOST, 2 * level + 1, AttributeModifier.Operation.ADD_VALUE));
		} else {
			attribute.removeModifier(EFFICIENCY_BOOST);
		}
	}
}
