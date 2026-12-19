package dev.zero.companion;
import java.util.*;
public class PlacementPlannerTest {
  static void check(boolean c,String m){if(!c)throw new AssertionError(m);}
  public static void main(String[] args){
    int w=180,h=360;int[] p=new int[w*h];Arrays.fill(p,100);
    for(int y=0;y<h;y++)for(int x=0;x<w/2;x++)p[y*w+x]=(x+y)%2==0?0:255;
    PlacementPlanner.Choice c=PlacementPlanner.choose(p,w,h,100,-1,-1,0,0);check(c.x>w/2,"Should prefer quiet right side");check(c.y>0&&c.y+c.height<h,"Stay inside display");
    Arrays.fill(p,60);c=PlacementPlanner.choose(p,w,h,100,105,130,72,100);check(c.x==105&&c.y==130,"Hysteresis must keep an existing quiet position");
    p=new int[360*180];c=PlacementPlanner.choose(p,360,180,200,-1,-1,0,0);check(c.height<90&&c.x+c.width<360&&c.y+c.height<180,"Landscape should stay bounded");
    try{PlacementPlanner.choose(new int[2],100,100,80,0,0,0,0);throw new AssertionError("Invalid dimensions accepted");}catch(IllegalArgumentException expected){}
    System.out.println("PASS: low-detail placement, side preference, stability, bounds and invalid input.");
  }
}
