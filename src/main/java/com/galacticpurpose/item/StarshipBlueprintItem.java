package com.galacticpurpose.item;

import com.galacticpurpose.entity.InterstellarShipEntity;
import com.galacticpurpose.registry.ModBlocks;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Schematic Blueprint for the Horizon Lander. Blank blueprints fabricate a new ship on a
 * Ship Assembly Pad; Packed blueprints carry a Survival-recovered lander's Fuel & Flux charge
 * and can be redeployed cleanly onto any pad or solid flat terrain.
 */
public class StarshipBlueprintItem extends Item {
	public static final String TAG_PACKED = "PackedShip";
	public static final String TAG_FUEL = "PackedFuel";
	public static final String TAG_ENERGY = "PackedEnergy";
	public static final String TAG_ORIGIN_DIM = "OriginDim";
	public static final String TAG_ORIGIN_X = "OriginX";
	public static final String TAG_ORIGIN_Y = "OriginY";
	public static final String TAG_ORIGIN_Z = "OriginZ";

	public StarshipBlueprintItem(Properties properties) {
		super(properties);
	}

	public static boolean isPacked(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return data != null && data.copyTag().getBoolean(TAG_PACKED);
	}

	public static int readPackedFuel(ItemStack stack, int fallback) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data == null) {
			return fallback;
		}
		CompoundTag tag = data.copyTag();
		return tag.getBoolean(TAG_PACKED) ? tag.getInt(TAG_FUEL) : fallback;
	}

	public static long readPackedEnergy(ItemStack stack, long fallback) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data == null) {
			return fallback;
		}
		CompoundTag tag = data.copyTag();
		return tag.getBoolean(TAG_PACKED) ? tag.getLong(TAG_ENERGY) : fallback;
	}

	public static ResourceLocation readOriginDim(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data == null) {
			return null;
		}
		CompoundTag tag = data.copyTag();
		if (!tag.getBoolean(TAG_PACKED) || !tag.contains(TAG_ORIGIN_DIM)) {
			return null;
		}
		return ResourceLocation.tryParse(tag.getString(TAG_ORIGIN_DIM));
	}

	public static BlockPos readOriginCorePos(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data == null) {
			return null;
		}
		CompoundTag tag = data.copyTag();
		if (!tag.getBoolean(TAG_PACKED) || !tag.contains(TAG_ORIGIN_X)) {
			return null;
		}
		return new BlockPos(tag.getInt(TAG_ORIGIN_X), tag.getInt(TAG_ORIGIN_Y), tag.getInt(TAG_ORIGIN_Z));
	}

	public static void writePackedState(ItemStack stack, int fuel, long energy) {
		writePackedState(stack, fuel, energy, null, null);
	}

	public static void writePackedState(
		ItemStack stack,
		int fuel,
		long energy,
		ResourceLocation originDimId,
		BlockPos originCorePos
	) {
		CompoundTag tag = new CompoundTag();
		tag.putBoolean(TAG_PACKED, true);
		tag.putInt(TAG_FUEL, Math.max(0, Math.min(InterstellarShipEntity.MAX_FUEL, fuel)));
		tag.putLong(TAG_ENERGY, Math.max(0L, Math.min(InterstellarShipEntity.MAX_ENERGY, energy)));
		if (originDimId != null && originCorePos != null) {
			tag.putString(TAG_ORIGIN_DIM, originDimId.toString());
			tag.putInt(TAG_ORIGIN_X, originCorePos.getX());
			tag.putInt(TAG_ORIGIN_Y, originCorePos.getY());
			tag.putInt(TAG_ORIGIN_Z, originCorePos.getZ());
		}
		CustomData.set(DataComponents.CUSTOM_DATA, stack, tag);
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		Level level = ctx.getLevel();
		BlockPos pos = ctx.getClickedPos();
		BlockState state = level.getBlockState(pos);
		if (state.is(ModBlocks.SHIP_ASSEMBLY_PAD)) {
			// Handled strictly by ShipAssemblyPadBlock (valid 9x6x9 Shipyard or Creative only!)
			return InteractionResult.PASS;
		}
		if (!level.isClientSide && ctx.getPlayer() != null) {
			ctx.getPlayer().displayClientMessage(
				Component.translatable("message.galacticpurpose.blueprint_needs_shipyard")
					.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
				false
			);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		if (isPacked(stack)) {
			int fuel = readPackedFuel(stack, 0);
			long energy = readPackedEnergy(stack, 0L);
			tooltip.add(
				Component.translatable("tooltip.galacticpurpose.blueprint_packed", fuel, energy / 1000L)
					.withStyle(ChatFormatting.AQUA)
			);
			tooltip.add(
				Component.translatable("tooltip.galacticpurpose.blueprint_deploy_hint")
					.withStyle(ChatFormatting.GRAY)
			);
		} else {
			tooltip.add(
				Component.translatable("tooltip.galacticpurpose.blueprint_empty")
					.withStyle(ChatFormatting.GRAY)
			);
		}
	}
}
