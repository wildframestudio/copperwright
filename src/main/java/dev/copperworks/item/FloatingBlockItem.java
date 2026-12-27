package dev.copperworks.item;

import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Un bloque que, además de ponerse como siempre, se puede dejar encima del agua como un nenúfar. */
public class FloatingBlockItem extends BlockItem {
	public FloatingBlockItem(Block block, Properties properties) {
		super(block, properties);
	}

	/** Al apuntar al fondo a través del agua no se hunde: se deja que use() la ponga en la superficie. */
	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!context.getLevel().getFluidState(new BlockPlaceContext(context).getClickedPos()).isEmpty()) {
			return InteractionResult.PASS;
		}
		return super.useOn(context);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		// Vale cualquier agua, también la que corre: en una alberca el centro muchas veces no es fuente.
		BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
		if (hit.getType() != HitResult.Type.BLOCK || !level.getFluidState(hit.getBlockPos()).is(FluidTags.WATER)
				|| !level.getFluidState(hit.getBlockPos().above()).isEmpty()) {
			return super.use(level, player, hand);
		}
		return super.useOn(new UseOnContext(player, hand, hit.withPosition(hit.getBlockPos().above())));
	}
}
