package copperweaver;

import java.io.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.nio.charset.StandardCharsets;
import static copperweaver.RigTest.require;

public class DetailTest {
    private static InputStream asset(String path){
        var in=DetailTest.class.getResourceAsStream("/"+path);
        require(in!=null,"missing "+path);
        return in;
    }
    private static String text(String path) throws IOException{
        try(var in=asset(path)){return new String(in.readAllBytes(),StandardCharsets.UTF_8);}
    }
    public static void main(String[] args) throws Exception{
        int[] tufts={0};
        Anatomy.draw(32,(p,n,u,v,c,e)->{if(u>.5 && u<.9)tufts[0]++;});
        require(tufts[0]>=3200,"missing fur geometry");
        String base="assets/copperweaver/";
        BufferedImage hide=ImageIO.read(asset(base+"textures/entity/goliath.png"));
        require(hide.getWidth()>=128 && hide.getColorModel().hasAlpha(),"no fine cutout hairs");
        var icon=ImageIO.read(asset(base+"textures/item/weaver_fang.png"));
        int visible=0;
        for(int x=0;x<icon.getWidth();x++)for(int y=0;y<icon.getHeight();y++)
            if((icon.getRGB(x,y)>>>24)>0)visible++;
        require(visible>=150 && visible<icon.getWidth()*icon.getHeight()*.75,"fang silhouette");
        require(text(base+"models/item/weaver_fang.json").contains("copperweaver:item/weaver_fang"),"icon");
        for(String lang:new String[]{"ru_ru","en_us"})
            require(text(base+"lang/"+lang+".json").contains("item.copperweaver.weaver_fang"),"lang "+lang);
        String loot=text("data/copperweaver/loot_tables/entities/goliath.json");
        require(loot.contains("copperweaver:weaver_fang") && !loot.contains("looting"),"single trophy");
        require(DetailTest.class.getResource("/data/copperweaver/loot_tables/entities/broodling.json")==null,
                "broodlings must not drop trophies");
        System.out.println("Tufts "+tufts[0]/4+", fang icon and loot OK");
    }
}
