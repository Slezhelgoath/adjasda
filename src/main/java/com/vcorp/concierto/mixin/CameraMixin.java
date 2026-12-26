package com.vcorp.concierto.mixin;

import com.vcorp.concierto.Coreografia;
import com.vcorp.concierto.client.ConciertoCliente;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setPos(double x, double y, double z);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "update", at = @At("TAIL"))
    private void vcorp$camaraCine(BlockView area, Entity focused, boolean thirdPerson, boolean inverse,
                                  float tickDelta, CallbackInfo ci) {
        if (!ConciertoCliente.activo()) return;
        Coreografia.Toma c = ConciertoCliente.toma(tickDelta);
        double dx = c.mx() - c.x(), dy = c.my() - c.y(), dz = c.mz() - c.z();
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        setRotation(yaw, pitch);
        setPos(c.x(), c.y(), c.z());
    }
}
