import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;
import javax.imageio.ImageIO;

// Longitudinal, low contrast guard hairs. Tinting is per segment in the renderer.
public class Hide {
    public static void main(String[] args) throws Exception {
        var im=new BufferedImage(16,16,BufferedImage.TYPE_INT_RGB);
        var random=new Random(714);
        for(int x=0;x<16;x++){
            int fiber=0;
            for(int y=0;y<16;y++){
                if(y==0 || random.nextInt(4)==0)fiber=random.nextInt(52);
                int gray=x>=12?255:178+fiber+random.nextInt(26);
                im.setRGB(x,y,gray*0x010101);
            }
        }
        var out=new File(args[0]);
        out.getParentFile().mkdirs();
        ImageIO.write(im,"png",out);
    }
}
