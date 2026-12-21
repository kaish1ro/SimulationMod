package copperelder;

import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.*;

@Mod(CopperElder.ID)
public final class CopperElder {
    static final String ID="copperelder";
    static final ResourceLocation FANG=new ResourceLocation("copperweaver","weaver_fang");
    static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,ID);
    static final RegistryObject<EntityType<Elder>> TYPE=TYPES.register("elder",
        ()->EntityType.Builder.<Elder>m_20704_(Elder::new,MobCategory.MISC)
            .m_20699_(.6f,Costume.HEIGHT).m_20702_(8).m_20712_(ID+":elder"));
    static final SimpleChannel NET=NetworkRegistry.newSimpleChannel(new ResourceLocation(ID,"talk"),
        ()->"1","1"::equals,"1"::equals);

    record Panel(int id, UUID token, Quest.Stage stage, boolean hasFang, boolean response){}
    record Reply(UUID token, Quest.Action action){}
    private record Visit(UUID token, UUID elder, long expires, Quest.Stage stage){}
    // Only the server thread accesses this map. A response consumes its visit.
    private static final Map<ServerPlayer,Visit> visits=new WeakHashMap<>();

    public CopperElder(FMLJavaModLoadingContext ctx){
        var bus=ctx.getModEventBus();
        TYPES.register(bus);
        bus.addListener(this::attributes);
        MinecraftForge.EVENT_BUS.addListener(this::commands);
        NET.messageBuilder(Panel.class,0,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((m,b)->{b.m_130130_(m.id);b.m_130077_(m.token);b.m_130068_(m.stage);
                b.writeBoolean(m.hasFang);b.writeBoolean(m.response);})
            .decoder(b->new Panel(b.m_130242_(),b.m_130259_(),b.m_130066_(Quest.Stage.class),b.readBoolean(),b.readBoolean()))
            .consumerMainThread((m,c)->Dialogue.show(m)).add();
        NET.messageBuilder(Reply.class,1,NetworkDirection.PLAY_TO_SERVER)
            .encoder((m,b)->{b.m_130077_(m.token);b.m_130068_(m.action);})
            .decoder(b->new Reply(b.m_130259_(),b.m_130066_(Quest.Action.class)))
            .consumerMainThread((m,c)->answer(c.get().getSender(),m)).add();
    }
    private void attributes(EntityAttributeCreationEvent event){
        event.put(TYPE.get(),Mob.m_21552_().m_22265_());
    }
    private void commands(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.m_82127_("elderquest").executes(c->{
            ServerPlayer p=c.getSource().m_81375_();
            String text=switch(Journal.of(p).get(p.m_20148_())){
                case NEW -> "Поговорите со старостой Савелием.";
                case HUNT -> fang(p).isPresent() ? "Вернитесь к Савелию и передайте ему клык."
                    : "Найдите Медного ткача в заброшенной шахте и добудьте его клык.";
                case DONE -> "Клык у Савелия. Задание завершено.";
            };
            p.m_213846_(Component.m_237113_("§6Последняя смена §8• §f"+text));
            return 1;
        }));
    }
    private static Optional<ItemStack> fang(ServerPlayer p){
        var item=ForgeRegistries.ITEMS.getValue(FANG);
        if(item==null)return Optional.empty();
        var inv=p.m_150109_();
        for(int i=0;i<inv.m_6643_();i++){
            ItemStack stack=inv.m_8020_(i);
            if(!stack.m_41619_() && stack.m_150930_(item))return Optional.of(stack);
        }
        return Optional.empty();
    }
    static void open(ServerPlayer p,Elder npc){send(p,npc,false);}
    private static void send(ServerPlayer p,Elder npc,boolean response){
        Quest.Stage stage=Journal.of(p).get(p.m_20148_());
        UUID token=UUID.randomUUID();
        visits.put(p,new Visit(token,npc.m_20148_(),p.m_9236_().m_46467_()+3600,stage));
        NET.send(PacketDistributor.PLAYER.with(()->p),new Panel(npc.m_19879_(),token,stage,fang(p).isPresent(),response));
    }
    static void answer(ServerPlayer p, Reply reply){
        if(p==null)return;
        Visit visit=visits.get(p);
        if(visit==null || !visit.token.equals(reply.token))return;
        visits.remove(p);
        if(!(p.m_284548_().m_8791_(visit.elder) instanceof Elder npc) || !npc.accessible(p))return;
        var journal=Journal.of(p);
        var stage=journal.get(p.m_20148_());
        if(stage!=visit.stage || p.m_9236_().m_46467_()>visit.expires){open(p,npc);return;}
        var next=Quest.apply(stage,reply.action,true,()->{
            var found=fang(p);
            if(found.isEmpty())return false;
            found.get().m_41774_(1);
            p.m_150109_().m_6596_();
            return true;
        });
        journal.set(p.m_20148_(),next);
        send(p,npc,true);
    }
}
