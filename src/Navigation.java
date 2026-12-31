package cn.practice.light;

import java.util.ArrayList;

// 只记录页面和滚动坐标，不缓存包含密钥的编辑控件。
final class Navigation {
    private final ArrayList<Integer> stack=new ArrayList<>();
    int page=-1;
    int offset;
    void open(int next,int y){
        if(next!=page){
            stack.add(page);
            stack.add(Math.max(0,y));
            offset=0;
        }else offset=Math.max(0,y);
        page=next;
    }
    void back(){
        if(stack.size()<2){page=-1;offset=0;return;}
        offset=stack.remove(stack.size()-1);
        page=stack.remove(stack.size()-1);
    }
    ArrayList<Integer> save(int y){
        ArrayList<Integer> out=new ArrayList<>(stack);
        out.add(page);
        out.add(Math.max(0,y));
        return out;
    }
    void restore(ArrayList<Integer> saved){
        if(saved==null || saved.size()<2 || saved.size()%2!=0)return;
        stack.clear();
        stack.addAll(saved);
        back();
    }
}
