package dev.copperworks.mixin;

import dev.copperworks.book.Manual;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** El atril acepta el manual del mod como libro y avisa cuando cambia lo que tiene. */
@Mixin(LecternBlockEntity.class)
public abstract class LecternBlockEntityMixin {
	@Shadow
	private ItemStack book;

	@Inject(method = "hasBook", at = @At("HEAD"), cancellable = true)
	private void copperworks$manual(CallbackInfoReturnable<Boolean> result) {
		if (Manual.is(book)) {
			result.setReturnValue(true);
		}
	}

	@Inject(method = "setBook(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/player/Player;)V", at = @At("TAIL"))
	private void copperworks$placed(ItemStack stack, Player player, CallbackInfo info) {
		Manual.lecternChanged((LecternBlockEntity) (Object) this);
	}

	@Inject(method = "clearContent", at = @At("TAIL"))
	private void copperworks$cleared(CallbackInfo info) {
		Manual.lecternChanged((LecternBlockEntity) (Object) this);
	}
}
