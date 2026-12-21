package copperelder;

// Activate a choice on key-up. Repeated key-down events cannot traverse pages.
final class Selection {
    private int key=-1, index=-1;
    // Swallow repeats of a held key until release if the mouse changed pages.
    void cancel(){index=-1;}
    void press(int code,int selected){
        if(key==-1){key=code;index=selected;}
    }
    int release(int code){
        if(key!=code)return -1;
        key=-1;
        return index;
    }
}
