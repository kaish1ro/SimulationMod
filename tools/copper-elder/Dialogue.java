package copperelder;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=CopperElder.ID,value=Dist.CLIENT)
public final class Dialogue extends Screen {
    static final int GOLD=0xffffcf73, WHITE=0xfffffff8;
    final CopperElder.Panel panel;
    Story page;
    private Quest.Action pending;
    private final Selection keys=new Selection();
    private int choice=-1, prevX=-1,prevY=-1, ticks, waiting;
    private Subtitles layout;
    private final int[] widths=new int[3];

    private Dialogue(CopperElder.Panel panel){
        super(Component.m_237113_("Савелий • Последняя смена"));
        this.panel=panel;
        page=Story.start(panel.stage(),panel.hasFang(),panel.response());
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
        return layout==null?-1:layout.hit(x,y,widths);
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
        else {keys.cancel();page=next;choice=-1;layout=null;}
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
    private void text(GuiGraphics g,net.minecraft.util.FormattedCharSequence line,int x,int y,int color){
        f_96547_.m_168645_(line,x,y,color,0xff241c19,g.m_280168_().m_85850_().m_252922_(),
            g.m_280091_(),0xf000f0);
    }
    private void centered(GuiGraphics g,net.minecraft.util.FormattedCharSequence line,int y,int color){
        text(g,line,(f_96543_-f_96547_.m_92724_(line))/2,y,color);
    }

    @Override public void m_88315_(GuiGraphics g,int mx,int my,float partial){
        int w=f_96543_,h=f_96544_;
        String speech=page.text.replace("Медный ткач","§6Медный ткач§r")
            .replace("клык Медного ткача","§dклык Медного ткача§r")
            .replace("его клык","§dего клык§r");
        var lines=f_96547_.m_92923_(Component.m_237113_(speech),Math.min(w-32,Math.max(288,Math.min(416,w*7/10))));
        int width=0;
        String[] answers=page.lines();
        for(int i=0;i<answers.length;i++){
            widths[i]=28+f_96547_.m_92895_(answers[i]);
            width=Math.max(width,widths[i]);
        }
        layout=Subtitles.layout(w,h,lines.size(),answers.length,width);
        if(mx!=prevX || my!=prevY){choice=hit(mx,my);prevX=mx;prevY=my;}
        centered(g,Component.m_237113_("[ Савелий ]").m_7532_(),layout.nameY(),GOLD);
        int y=layout.nameY()+14;
        for(var line:lines){
            centered(g,line,y,WHITE);
            y+=12;
        }
        for(int i=0;i<answers.length;i++){
            int sy=layout.y()+i*Subtitles.STEP+4;
            int color=i==choice?GOLD:WHITE;
            String key="["+(i+1)+"]";
            text(g,Component.m_237113_(key).m_7532_(),layout.x()+3,sy,GOLD);
            text(g,Component.m_237113_(answers[i]).m_7532_(),layout.x()+23,sy,color);
            if(i==choice)text(g,Component.m_237113_(">").m_7532_(),layout.x()-6,sy,GOLD);
        }
        g.m_280262_();
    }
}
