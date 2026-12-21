package copperelder;

import static copperelder.Costume.Part.*;

class ProportionsTest {
    // At 36 units tall a classic 8:4:4 torso, arm and leg span 9, 4.5, 4.5 units.
    private static void section(Costume.Part part, int side, double y, double width, double depth) {
        boolean fits=Costume.boxes.stream().anyMatch(b->b.part()==part && Math.signum(b.x())==side
            && b.y()<=y && b.y()+b.h()>y && b.w()>=width && b.w()<=width+1.25 && b.d()>=depth);
        if(!fits)throw new AssertionError("Wrong proportions at "+part+" side "+side+" y "+y);
    }

    public static void main(String[] args) {
        section(COAT,0,19,9,4.5);
        section(HEAD,0,29,8.5,7.5);
        for(int s:new int[]{-1,1}){
            var arm=s<0?LEFT:RIGHT;
            section(arm,s,20,4.3,4.2);
            section(arm,s,16,4.1,4);
            section(arm,s,13,4.1,4);
            section(COAT,s,12,4.4,4.3);
            section(COAT,s,8,4.3,4.2);
            section(COAT,s,4,4.3,4.2);
            var shoulder=Costume.boxes.stream().filter(b->b.part()==arm && b.y()>22).findFirst().orElseThrow();
            double edge=Math.abs(shoulder.x())+shoulder.w()/2;
            if(edge<9 || edge>10.2)throw new AssertionError("Shoulder width "+edge);
        }
        var book=Costume.boxes.stream().filter(b->b.part()==BOOK && b.h()>4).findFirst().orElseThrow();
        var hand=Costume.boxes.stream().filter(b->b.part()==LEFT && b.w()>4 && b.y()<13).findFirst().orElseThrow();
        if(Math.abs(hand.x()-book.x())>.5 || book.y()+book.h()<hand.y())
            throw new AssertionError("Disconnected ledger");
        System.out.println("Torso, head, sleeve, forearm, hand, leg, boot and ledger proportions checked");
    }
}
