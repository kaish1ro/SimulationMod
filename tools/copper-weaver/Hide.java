import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;
import javax.imageio.ImageIO;

// Atlas: dense brushed cuticle, two different cutout fans and an unshaded white strip.
public class Hide {
    private static void save(BufferedImage image,String path) throws Exception {
        var file=new File(path);
        file.getParentFile().mkdirs();
        ImageIO.write(image,"png",file);
    }
    public static void main(String[] args) throws Exception {
        var im=new BufferedImage(256,128,BufferedImage.TYPE_INT_ARGB);
        var random=new Random(714);
        for(int x=0;x<256;x++){
            int fiber=0;
            for(int y=0;y<128;y++){
                if(y==0 || random.nextInt(18)==0)fiber=random.nextInt(85);
                int gray=x>=226?255:147+fiber+random.nextInt(24);
                if(x<130 || x>=226)im.setRGB(x,y,0xff000000|gray*0x010101);
            }
        }
        for(int fan:new int[]{136,180})for(int i=0;i<10;i++){
            double root=6+random.nextDouble()*27;
            double tip=2+i*3.9;
            double curve=random.nextDouble()*6-3;
            int height=i==5?123:49+random.nextInt(70);
            for(int j=0;j<=height;j++){
                double t=(double)j/height;
                int x=fan+(int)(root*(1-t)+tip*t+curve*Math.sin(t*Math.PI));
                int gray=(int)(156+78*t+random.nextInt(21));
                for(int k=0;k<(t<.59?3:t<.82?2:1);k++)
                    im.setRGB(x+k,125-j,0xff000000|gray*0x010101);
            }
        }
        save(im,args[0]);
        save(fang(),args[1]);
    }
    // A hooked chitin fang, with an oxidised copper socket and amber ocellus.
    private static BufferedImage fang(){
        var im=new BufferedImage(32,32,BufferedImage.TYPE_INT_ARGB);
        String[] art={
            "                ######",
            "              ##433334##",
            "             #4432122334#",
            "            #3521abba1234#",
            "           #4521abccba1234#",
            "           #621abcddcba124#",
            "          #6421abcddcba123#",
            "          #53121abccba1224#",
            "         #7543211abba12335#",
            "         #475443211122346#",
            "          #4876543333456#",
            "          #348877655666#",
            "           #3367888776#",
            "           #223446665#",
            "           #43223334#",
            "           #8543223#",
            "           #9864323#",
            "           #987543#",
            "          #9876543#",
            "          #987543#",
            "         #987654#",
            "        #987654#",
            "       #987654#",
            "      #987654#",
            "     #987654#",
            "   ##987654#",
            "  #998765##",
            " #98765##",
            "#765###",
            "####"
        };
        int[] colors={0x180f19,0x341c24,0x502932,0x724039,0x98533c,0xb87047,
                0xd79154,0xebb978,0xffdfa0,0xfff6cf,0x711f1a,0xb83315,0xff751b,0xffdd52};
        for(int y=0;y<art.length;y++)for(int x=0;x<art[y].length();x++){
            int i="#123456789abcd".indexOf(art[y].charAt(x));
            if(i>=0)im.setRGB(x+2,y+1,0xff000000|colors[i]);
        }
        return im;
    }
}
