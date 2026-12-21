package copperelder;

import java.nio.charset.StandardCharsets;

class AppearanceTest {
    public static void main(String[] args) throws Exception {
        var problems=new java.util.ArrayList<String>();
        try(var stream=AppearanceTest.class.getResourceAsStream("Dialogue.class")){
            String code=new String(stream.readAllBytes(),StandardCharsets.ISO_8859_1);
            for(String op:new String[]{"m_280024_","m_280509_"})
                if(code.contains(op))problems.add("dialogue background "+op);
        }
        double top=Costume.boxes.stream().mapToDouble(b->b.y()+b.h()).max().orElseThrow();
        try {
            float height=Costume.class.getDeclaredField("HEIGHT").getFloat(null);
            float scale=Costume.class.getDeclaredField("SCALE").getFloat(null);
            if(Math.abs(height-1.95)>.001 || Math.abs(top*scale-height)>.001)
                problems.add("model and hitbox must both be adult villager height");
        } catch(NoSuchFieldException e){ problems.add("missing shared villager scale"); }
        for(var b:Costume.boxes)if(b.part()==Costume.Part.BOOK && (b.y()+b.h()>top*.43 || b.x()>-3)){
            problems.add("ledger must be carried low to the side");break;
        }
        if(!problems.isEmpty())throw new AssertionError(problems);
        System.out.println("Adult villager height, low ledger and transparent conversation verified");
    }
}
