package com.eveships.init;

import com.eveships.EveShipsMod;
import com.eveships.entity.CynoFieldEntity;
import com.eveships.entity.DroneEntity;
import com.eveships.entity.MissileEntity;
import com.eveships.entity.ShipEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> REG =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, EveShipsMod.MODID);

    /** Base box is 1.0 x 0.55; the entity scales it per hull class. */
    public static final RegistryObject<EntityType<ShipEntity>> SHIP = REG.register("ship",
            () -> EntityType.Builder.<ShipEntity>of(ShipEntity::new, MobCategory.MISC)
                    .sized(1.0f, 0.55f)
                    .clientTrackingRange(20)   // 320 blocks: doubled render range
                    .updateInterval(1)
                    .build("eveships:ship"));

    public static final RegistryObject<EntityType<MissileEntity>> MISSILE = REG.register("missile",
            () -> EntityType.Builder.<MissileEntity>of(MissileEntity::new, MobCategory.MISC)
                    .sized(0.3f, 0.3f)
                    .clientTrackingRange(16)   // 256 blocks: doubled render range
                    .updateInterval(1)
                    .build("eveships:missile"));

    /** Drones / fighters launched from a ship's drone or fighter bay. */
    public static final RegistryObject<EntityType<DroneEntity>> DRONE = REG.register("drone",
            () -> EntityType.Builder.<DroneEntity>of(DroneEntity::new, MobCategory.MISC)
                    .sized(0.7f, 0.5f)
                    .clientTrackingRange(20)   // 320 blocks: doubled render range
                    .updateInterval(1)
                    .build("eveships:drone"));

    /** A lit cynosural field (诱导信标): capital ships can jump to it while it burns. */
    public static final RegistryObject<EntityType<CynoFieldEntity>> CYNO_FIELD = REG.register("cyno_field",
            () -> EntityType.Builder.<CynoFieldEntity>of(CynoFieldEntity::new, MobCategory.MISC)
                    .sized(2.0f, 3.0f)
                    .clientTrackingRange(64)   // 1024 blocks: the whole jump range (1000)
                    .updateInterval(10)
                    .build("eveships:cyno_field"));
}
