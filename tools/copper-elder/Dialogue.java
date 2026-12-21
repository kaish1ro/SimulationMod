package copperelder;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod.EventBusSubscriber(modid=CopperElder.ID,value=Dist.CLIENT)
public final class Dialogue extends Screen {
    static final int GOLD=0xfffac884, PAPER=0xffffeed2, GREEN=0xff9edcca;
    final CopperElder.Panel panel;
    Story page;
    private Quest.Action pending;
    private final Selection keys=new Selection();
    private int choice=-1, prevX=-1,prevY=-1, ticks, waiting;
    private int left,top,width;
    private final ItemStack icon;

    private Dialogue(CopperElder.Panel panel){
        super(Component.m_237113_("Савелий • Последняя смена"));
        this.panel=panel;
        page=Story.start(panel.stage(),panel.hasFang(),panel.response());
        icon=new ItemStack(ForgeRegistries.ITEMS.getValue(CopperElder.FANG));
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Pre e){
        if(Minecraft.m_91087_().f_91080_ instanceof Dialogue)e.setCanceled(true);
    }
    @SubscribeEvent public static void hand(net.minecraftforge.client.event.RenderHandEvent e){
        if(Minecraft.m_91087_().f_91080_ instanceof Dialogue)e.setCanceled(true);
    }
    static void show(CopperElder.Panel panel){
        var game=Minecraft.m_91087_();
        if(game.f_91073_==null || !(game.f_91073_.m_6815_(panel.id()) instanceof Elder))return;
        var next=new Dialogue(panel);
        if(panel.response()){
            if(!(game.f_91080_ instanceof Dialogue old) || old.pending==null || old.panel.id()!=panel.id())return;
            next.page=Story.afterReply(old.pending,panel.stage(),panel.hasFang());
        }
        game.m_91152_(next);
    }
    @Override public boolean m_7043_(){return false;}
    @Override public void m_86600_(){
        ticks++;
        var level=f_96541_.f_91073_;
        var p=f_96541_.f_91074_;
        if(p==null || level==null || !p.m_6084_() || !(level.m_6815_(panel.id()) instanceof Elder npc)
              || !npc.m_6084_() || p.m_20280_(npc)>16 || ticks>=3500 || waiting>0 && ++waiting>100)m_7379_();
    }
    private int hit(double x,double y){
        if(x<left || x>=left+width || y<top)return -1;
        int i=(int)((y-top)/19);
        return i<page.lines().length && y-top-i*19<17?i:-1;
    }
    private void choose(int i){
        if(waiting!=0 || i<0 || i>=page.lines().length)return;
        if(i==0 && (page==Story.OFFER || page==Story.RETURN)){
            waiting=1;
            pending=page==Story.OFFER?Quest.Action.ACCEPT:Quest.Action.GIVE;
            CopperElder.NET.sendToServer(new CopperElder.Reply(panel.token(),pending));
            return;
        }
        var next=page.next(i);
        if(next==null)m_7379_();
        else {page=next;choice=-1;}
    }
    @Override public boolean m_6375_(double x,double y,int button){
        if(button!=0)return false;
        choose(hit(x,y));return true;
    }
    @Override public boolean m_7933_(int key,int scan,int mods){
        if(key>=49 && key<=51)keys.press(key,key-49);
        else if(key==264 || key==265){
            int n=page.lines().length;
            choice=choice<0?(key==264?0:n-1):Math.floorMod(choice+(key==264?1:-1),n);
        } else if(key==257 || key==335)keys.press(key,choice);
        else return super.m_7933_(key,scan,mods);
        return true;
    }
    @Override public boolean m_7920_(int key,int scan,int mods){
        int selected=keys.release(key);
        if(selected<0)return super.m_7920_(key,scan,mods);
        choose(selected);
        return true;
    }
    private void diamond(GuiGraphics g,int x,int y,int color){
        for(int i=-3;i<=3;i++){
            int r=3-Math.abs(i);
            g.m_280509_(x-r,y+i,x+r+1,y+i+1,color);
        }
    }
    @Override public void m_88315_(GuiGraphics g,int mx,int my,float partial){
        int w=f_96543_,h=f_96544_;
        boolean wide=w>=452;
        int span=Math.min(w-20,590), x=(w-span)/2;
        width=wide?186:span;
        int box=wide?span-width-12:span;
        int bottom=h-12;
        left=x+span-width;
        top=bottom-page.lines().length*19+2;
        var lines=f_96547_.m_92923_(Component.m_237113_(page.text),box-26);
        int end=wide?bottom:top-6, y=end-30-11*lines.size();
        g.m_280024_(0,Math.max(0,y-54),w,h,0x00090809,0xef090808);
        // Quest ribbon. Keep the centre of the screen free for the actor.
        String status=switch(panel.stage()){
            case NEW -> "Последняя смена";
            case HUNT -> panel.hasFang()?"Передайте клык Савелию":"Добудьте клык Медного ткача";
            case DONE -> "Последняя смена  •  Завершено";
        };
        int mid=w/2, half=f_96547_.m_92895_(status)/2+18;
        g.m_280509_(mid-half,9,mid+half,29,0xd9131c1b);
        g.m_280509_(mid-half,28,mid+half,29,0xff9a7046);
        diamond(g,mid-half+8,18,GOLD);diamond(g,mid+half-8,18,GOLD);
        g.m_280137_(f_96547_,status,mid,15,panel.stage()==Quest.Stage.NEW?GOLD:GREEN);
        g.m_280024_(x,y,x+box,end,0xe81a2424,0xf00f1717);
        g.m_280509_(x,y,x+2,end,0xffcb9059);
        g.m_280509_(x+2,y,x+box,y+1,0x997d6551);
        diamond(g,x+14,y+11,GOLD);
        g.m_280488_(f_96547_,"Савелий",x+23,y+7,GOLD);
        g.m_280488_(f_96547_,"Староста Медного Брода",x+32+f_96547_.m_92895_("Савелий"),y+7,0xffa4beb4);
        for(int i=0;i<lines.size();i++)g.m_280648_(f_96547_,lines.get(i),x+13,y+22+i*11,PAPER);
        if(mx!=prevX || my!=prevY){choice=hit(mx,my);prevX=mx;prevY=my;}
        for(int i=0;i<page.lines().length;i++){
            int sy=top+i*19;
            boolean selected=i==choice, give=i==0 && page==Story.RETURN;
            g.m_280509_(left,sy,left+width,sy+17,selected?0xf034534c:0xe1141e1e);
            g.m_280509_(left,sy,left+2,sy+17,selected?GOLD:0xff658c7d);
            g.m_280488_(f_96547_,Integer.toString(i+1),left+7,sy+5,GOLD);
            String label=page.lines()[i];
            int len=f_96547_.m_92895_(label);
            float scale=Math.min(1f,(width-(give?40:24))/(float)Math.max(1,len));
            var pose=g.m_280168_();
            pose.m_85836_();pose.m_85837_(left+18,sy+5+4*(1-scale),0);pose.m_85841_(scale,scale,1);
            g.m_280488_(f_96547_,label,0,0,selected?GOLD:PAPER);
            pose.m_85849_();
            if(give)g.m_280480_(icon,left+width-18,sy);
        }
    }
}
