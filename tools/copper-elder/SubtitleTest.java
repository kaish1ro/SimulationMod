package copperelder;
class SubtitleTest {
    public static void main(String[] args) {
        for(int w:new int[]{320,390,480,640,1024})for(int h:new int[]{240,300,480}) {
            for(int n=1;n<=3;n++)for(int rows=1;rows<=6;rows++){
                var l=Subtitles.layout(w,h,rows,n,180);
                if(l.x()<0||l.x()+180>w||l.y()<0||l.y()+n*16>h||
                   l.nameY()<0||l.nameY()+14+rows*12>h)throw new AssertionError(l);
                if(l.y()<l.nameY()+14+rows*12 && l.nameY()<l.y()+16*n)throw new AssertionError(l);
                for(int i=0;i<n;i++)
                    if(l.hit(l.x()+12,l.y()+16*i+6)!=i)throw new AssertionError(l);
                if(l.hit(l.x()-1,l.y()+4)!=-1||l.hit(l.x()+20,l.y()+16*n)!=-1)
                    throw new AssertionError(l);
            }
        }
        System.out.println("Subtitle and reply bounds verified");
    }
}
