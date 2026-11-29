package com.galacticpurpose.item;

import com.galacticpurpose.entity.InterstellarShipEntity;
import com.galacticpurpose.network.ClientSoundEventPayload;
import com.galacticpurpose.wormhole.WormholeLinkCalculator;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Portable Starship Flight Director:
 * 1. Right-click a parked Horizon Lander to bind its telemetry transponder UUID.
 * 2. Right-click any target destination block in the same dimension to initiate an automated
 *    point-to-point ferry launch (identical spool -> aerodynamic takeoff climb -> vector-thrust flare
 *    -> skid touchdown), consuming Fuel proportional to distance.
 */
public class StarshipFlightDirectorItem extends Item {
	public static final String TAG_SHIP_UUID = "BoundShipUuid";
	public static final String TAG_SHIP_FUEL = "BoundShipFuel";

	public StarshipFlightDirectorItem(Properties properties) {
		super(properties);
	}

	public static void bindShip(ItemStack stack, InterstellarShipEntity ship, ServerPlayer player) {
		if (ship.shipMode() != InterstellarShipEntity.MODE_PARKED) {
			if (player != null) {
				player.displayClientMessage(
					Component.translatable("message.galacticpurpose.ship_relocate_busy").withStyle(ChatFormatting.YELLOW),
					true
				);
			}
			return;
		}
		CompoundTag tag = new CompoundTag();
		tag.putUUID(TAG_SHIP_UUID, ship.getUUID());
		tag.putInt(TAG_SHIP_FUEL, ship.fuelUnits());
		CustomData.set(DataComponents.CUSTOM_DATA, stack, tag);
		if (player != null) {
			ServerPlayNetworking.send(
				player, new ClientSoundEventPayload(ClientSoundEventPayload.EVENT_COUNTDOWN_PING, 0.65f, 1.35f)
			);
			player.displayClientMessage(
				Component.translatable(
					"message.galacticpurpose.flight_director_bound",
					ship.fuelUnits(),
					(int) WormholeLinkCalculator.MAX_RELOCATION_DISTANCE
				).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
				false
			);
		}
	}

	public static UUID getBoundShipUuid(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data == null) {
			return null;
		}
		CompoundTag tag = data.copyTag();
		return tag.hasUUID(TAG_SHIP_UUID) ? tag.getUUID(TAG_SHIP_UUID) : null;
	}

	@Override
	public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level, Player player, net.minecraft.world.InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide || !(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
			return net.minecraft.world.InteractionResultHolder.pass(stack);
		}
		if (!com.galacticpurpose.compat.SpaceCompatManager.get().isMars(sl)) {
			return net.minecraft.world.InteractionResultHolder.pass(stack);
		}
		UUID shipId = getBoundShipUuid(stack);
		InterstellarShipEntity ship = null;
		if (sp.getVehicle() instanceof InterstellarShipEntity ridden) {
			ship = ridden;
		} else if (shipId != null && sl.getEntity(shipId) instanceof InterstellarShipEntity bound && !bound.isRemoved()) {
			ship = bound;
		}
		if (ship == null) {
			sp.displayClientMessage(
				Component.translatable("message.galacticpurpose.flight_director_unbound").withStyle(ChatFormatting.YELLOW),
				true
			);
			return net.minecraft.world.InteractionResultHolder.consume(stack);
		}

		int tx, tz;
		String labelKey;
		int sectorNum = 0;
		if (sp.isShiftKeyDown()) {
			tx = 0;
			tz = 0;
			labelKey = "message.galacticpurpose.flight_director_mars_base";
		} else {
			var mars = com.galacticpurpose.terraforming.MarsTerraformingState.get(sl);
			int next = com.galacticpurpose.terraforming.MarsMagnetosphereRules.nearestMissingSector(
				mars.magnetosphereMask(), ship.getX(), ship.getZ()
			);
			if (next < 0) {
				sp.displayClientMessage(
					Component.translatable("message.galacticpurpose.magneto_all_complete").withStyle(ChatFormatting.GREEN),
					true
				);
				return net.minecraft.world.InteractionResultHolder.consume(stack);
			}
			tx = com.galacticpurpose.terraforming.MarsMagnetosphereRules.SECTOR_COORDS[next][0];
			tz = com.galacticpurpose.terraforming.MarsMagnetosphereRules.SECTOR_COORDS[next][1];
			sectorNum = next + 1;
			labelKey = "message.galacticpurpose.flight_director_mars_sector";
		}
		sl.getChunk(tx >> 4, tz >> 4);
		int groundY = Math.max(sl.getMinBuildHeight() + 8,
			sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx, tz));
		if (ship.tryStartRelocationFlight(sp, tx + 0.5, groundY, tz + 0.5)) {
			CompoundTag updated = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
			updated.putUUID(TAG_SHIP_UUID, ship.getUUID());
			updated.putInt(TAG_SHIP_FUEL, ship.fuelUnits());
			CustomData.set(DataComponents.CUSTOM_DATA, stack, updated);
			sp.displayClientMessage(
				(sectorNum > 0
					? Component.translatable(labelKey, sectorNum, tx, tz)
					: Component.translatable(labelKey, tx, tz)
				).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
				false
			);
		}
		return net.minecraft.world.InteractionResultHolder.sidedSuccess(stack, false);
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		Level level = ctx.getLevel();
		if (level.isClientSide) {
			return InteractionResult.sidedSuccess(true);
		}
		if (!(level instanceof ServerLevel serverLevel) || !(ctx.getPlayer() instanceof ServerPlayer player)) {
			return InteractionResult.PASS;
		}

		ItemStack stack = ctx.getItemInHand();
		UUID shipId = getBoundShipUuid(stack);
		if (shipId == null) {
			player.displayClientMessage(
				Component.translatable("message.galacticpurpose.flight_director_unbound").withStyle(ChatFormatting.YELLOW),
				false
			);
			return InteractionResult.CONSUME;
		}

		Entity entity = serverLevel.getEntity(shipId);
		if (!(entity instanceof InterstellarShipEntity ship) || ship.isRemoved()) {
			ServerPlayNetworking.send(
				player, new ClientSoundEventPayload(ClientSoundEventPayload.EVENT_ABORT_ALARM, 0.65f, 0.95f)
			);
			player.displayClientMessage(
				Component.translatable("message.galacticpurpose.flight_director_ship_missing").withStyle(ChatFormatting.RED),
				false
			);
			return InteractionResult.CONSUME;
		}

		BlockPos clicked = ctx.getClickedPos();
		BlockPos landingBase = clicked;
		if (ctx.getClickedFace() == Direction.UP || !level.getBlockState(clicked).getCollisionShape(level, clicked).isEmpty()) {
			BlockPos above = clicked.relative(ctx.getClickedFace());
			if (level.getBlockState(above).getCollisionShape(level, above).isEmpty()) {
				landingBase = ctx.getClickedFace() == Direction.UP ? clicked.above() : above;
			}
		}

		BlockState baseState = level.getBlockState(landingBase);
		double targetY = baseState.getCollisionShape(level, landingBase).isEmpty()
			? landingBase.getY()
			: landingBase.getY() + 1.0;

		if (ship.tryStartRelocationFlight(player, landingBase.getX() + 0.5, targetY, landingBase.getZ() + 0.5)) {
			CompoundTag updated = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
			updated.putInt(TAG_SHIP_FUEL, ship.fuelUnits());
			CustomData.set(DataComponents.CUSTOM_DATA, stack, updated);
		}
		return InteractionResult.CONSUME;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data != null && data.copyTag().hasUUID(TAG_SHIP_UUID)) {
			int fuel = data.copyTag().getInt(TAG_SHIP_FUEL);
			tooltip.add(
				Component.translatable("tooltip.galacticpurpose.flight_director_bound", fuel)
					.withStyle(ChatFormatting.AQUA)
			);
			tooltip.add(
				Component.translatable("tooltip.galacticpurpose.flight_director_use_target")
					.withStyle(ChatFormatting.GRAY)
			);
		} else {
			tooltip.add(
				Component.translatable("tooltip.galacticpurpose.flight_director_empty")
					.withStyle(ChatFormatting.GRAY)
			);
		}
	}
}
