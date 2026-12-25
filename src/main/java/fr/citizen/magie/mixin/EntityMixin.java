package fr.citizen.magie.mixin;

import fr.citizen.magie.Blocage;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Entity.class)
public abstract class EntityMixin {
    @ModifyVariable(method = "collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;",
            at = @At("HEAD"), argsOnly = true)
    private Vec3 citizenmagie$bloquer(Vec3 mouvement) {
        return Blocage.appliquer((Entity) (Object) this, mouvement);
    }
}
