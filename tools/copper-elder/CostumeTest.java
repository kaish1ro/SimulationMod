package copperelder;
class CostumeTest {
    public static void main(String[] args){
        for(var part:Costume.Part.values()){
            if(Costume.boxes.stream().noneMatch(b->b.part()==part))throw new AssertionError(part);
        }
        for(var b:Costume.boxes){
            if(b.w()<=0||b.h()<=0||b.d()<=0||b.y()<0||b.y()+b.h()>39
               ||Math.abs(b.x())+b.w()/2>12 || Math.abs(b.z())+b.d()/2>10)throw new AssertionError(b);
        }
        if(Costume.boxes.stream().filter(b->b.part()==Costume.Part.HEAD && b.y()>=31).count()<8)
            throw new AssertionError("flat hat");
        System.out.println("Model bounds and headwear checked: "+Costume.boxes.size());
    }
}
