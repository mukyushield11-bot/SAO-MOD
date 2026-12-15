package com.example.saomod.entity;

import com.example.saomod.ModEntities;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/**
 * Multipart Radius boss (saomod:radius) built from the four
 * approved view images. AI and the seven skills are inherited
 * from RadiusBossEntity; the visible body is seven part
 * entities (body / 4 wings / 2 arms) rendering baked mesh
 * groups, because the 102k-cube GeckoLib model froze the
 * client on summon. The KitMobs Radius (mk_wolf_db5360c531)
 * and the baked-mesh an_incarnate_of_the_radius are untouched.
 */
public class RadiusGeoEntity extends RadiusBossEntity {

    private final int[] partIds = new int[RadiusPartEntity.PART_COUNT];

    public RadiusGeoEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        java.util.Arrays.fill(partIds, -1);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive()) {
            return;
        }
        if (tickCount % 10 != 1) {
            return;
        }
        for (int part = 0; part < RadiusPartEntity.PART_COUNT; part++) {
            Entity existing = partIds[part] >= 0
                    ? level().getEntity(partIds[part]) : null;
            if (existing instanceof RadiusPartEntity p
                    && p.getOwnerId() == getId() && p.getPart() == part) {
                continue;
            }
            RadiusPartEntity p = new RadiusPartEntity(
                    ModEntities.RADIUS_PART.get(), level());
            p.setup(part, getId());
            p.setPos(getX(), getY(), getZ());
            p.setYRot(getYRot());
            if (level().addFreshEntity(p)) {
                partIds[part] = p.getId();
            }
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide) {
            for (int id : partIds) {
                Entity e = id >= 0 ? level().getEntity(id) : null;
                if (e instanceof RadiusPartEntity) {
                    e.discard();
                }
            }
        }
        super.remove(reason);
    }
}
