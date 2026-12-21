package copperelder;

import static copperelder.Costume.Part.*;

class SideViewTest {
    public static void main(String[] args) {
        for(var b:Costume.boxes){
            boolean arm=b.part()==LEFT || b.part()==RIGHT;
            boolean leg=b.part()==COAT && b.y()<14 && b.w()>4;
            if((arm || leg) && b.d()>6)throw new AssertionError("Overly deep limb "+b);
        }
        var cover=Costume.boxes.stream()
            .filter(b->b.part()==BOOK && b.h()>4 && b.w()>3 && b.d()<.5)
            .findFirst().orElseThrow();
        var hand=Costume.boxes.stream()
            .filter(b->b.part()==LEFT && b.w()>4 && b.y()<13).findFirst().orElseThrow();
        if(Math.abs(hand.z()-cover.z())>=(hand.d()+cover.d())/2 ||
           cover.y()+cover.h()<=hand.y() || cover.y()>=hand.y()+hand.h())
            throw new AssertionError("Book out of reach in side view");
    }
}
