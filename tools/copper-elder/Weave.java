import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import java.util.Random;
class Weave {
    public static void main(String[] args)throws Exception{
        BufferedImage image=new BufferedImage(64,64,BufferedImage.TYPE_INT_RGB);
        Random r=new Random(31);
        for(int y=0;y<64;y++)for(int x=0;x<64;x++){
            int t=Math.min(255,221+r.nextInt(31)+((x+y)%3==0?7:0));
            image.setRGB(x,y,t*0x010101);
        }
        var file=new File(args[0]);
        file.getParentFile().mkdirs();
        ImageIO.write(image,"png",file);
    }
}
