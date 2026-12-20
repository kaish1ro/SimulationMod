package copperweaver;

import com.eternity.simulation.village.PlotVillageData;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;

@Mod(CopperWeaver.ID)
public final class CopperWeaver {
    public static final String ID="copperweaver";
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,ID);
    static final RegistryObject<Item> FANG=ITEMS.register("weaver_fang",()->new Item(
            new Item.Properties().m_41487_(1).m_41497_(Rarity.RARE).m_41486_()));
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,ID);
    static final RegistryObject<EntityType<Goliath>> TYPE=TYPES.register("goliath",
        () -> EntityType.Builder.<Goliath>m_20704_(Goliath::new,MobCategory.MISC)
            .m_20699_(Chamber.WIDTH,Chamber.HEIGHT).m_20717_(1).m_20702_(6).m_20712_(ID+":goliath"));
    static final RegistryObject<EntityType<Broodling>> YOUNG=TYPES.register("broodling",
        () -> EntityType.Builder.<Broodling>m_20704_(Broodling::new,MobCategory.MISC)
            .m_20699_(.78f,.55f).m_20716_().m_20698_().m_20717_(2).m_20712_(ID+":broodling"));
    static final RegistryObject<EntityType<Silk>> SILK=TYPES.register("silk",
        () -> EntityType.Builder.<Silk>m_20704_(Silk::new,MobCategory.MISC)
            .m_20699_(.4f,.4f).m_20716_().m_20698_().m_20717_(1).m_20712_(ID+":silk"));

    public CopperWeaver(FMLJavaModLoadingContext context) {
        var bus=context.getModEventBus();
        ITEMS.register(bus);
        TYPES.register(bus);
        bus.addListener(this::attributes);
        MinecraftForge.EVENT_BUS.addListener(this::tick);
    }

    private void attributes(EntityAttributeCreationEvent event) {
        event.put(YOUNG.get(),Mob.m_21552_().m_22268_(Attributes.f_22276_,8).m_22265_());
        event.put(TYPE.get(),Mob.m_21552_().m_22268_(Attributes.f_22276_,120)
            .m_22268_(Attributes.f_22278_,1).m_22268_(Attributes.f_22279_,0).m_22265_());
    }

    // Separate from the village's own data. An offline replay resets ready during construction.
    private static final class Placement extends SavedData {
        long anchor=Long.MIN_VALUE;
        static Placement load(CompoundTag tag){
            var p=new Placement();
            p.anchor=tag.m_128454_("Roof");
            return p;
        }
        void mark(long value){
            if(anchor!=value){anchor=value;m_77762_();}
        }
        @Override public CompoundTag m_7176_(CompoundTag tag){
            tag.m_128356_("Roof",anchor);
            return tag;
        }
    }

    private void tick(TickEvent.ServerTickEvent event) {
        if(event.phase!=TickEvent.Phase.END)return;
        ServerLevel level=event.getServer().m_129783_();
        if(level==null || level.m_46467_()%20!=0)return;
        var data=PlotVillageData.get(level);
        var placed=level.m_8895_().m_164861_(Placement::load,Placement::new,"copperweaver_nest");
        if(!data.ready || data.origin==null){placed.mark(Long.MIN_VALUE);return;}
        BlockPos roof=data.origin.m_7918_(60,16,15);
        if(placed.anchor==roof.m_121878_() || !level.m_143340_(roof))return;
        if(!level.m_46832_(roof.m_7918_(-5,-3,-3),roof.m_7918_(5,0,3)))return;
        var area=new AABB(roof).m_82377_(6,4,4);
        boolean occupied=!level.m_45976_(Goliath.class,area).isEmpty();
        if(occupied){placed.mark(roof.m_121878_());return;}
        boolean clear=Chamber.fits((x,y,z)->{
            var state=level.m_8055_(roof.m_7918_(x,y,z));
            if(state.m_60795_())return 0;
            return state.m_60713_(Blocks.f_50069_) || state.m_60713_(Blocks.f_50334_)
                || state.m_60713_(Blocks.f_152496_)?1:-1;
        });
        if(!Chamber.mayPlace(data.ready,clear,placed.anchor==roof.m_121878_(),occupied))return;
        var spider=TYPE.get().m_20615_(level);
        if(spider==null)return;
        spider.m_7678_(roof.m_123341_()+.5,roof.m_123342_()-Chamber.HEIGHT,roof.m_123343_()+.5,90,0);
        if(level.m_7967_(spider))placed.mark(roof.m_121878_());
    }
}
