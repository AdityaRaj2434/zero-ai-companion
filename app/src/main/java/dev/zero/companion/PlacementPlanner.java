package dev.zero.companion;

/** Local contrast heuristic: finds a low-detail side region, never interprets text or app identity. */
final class PlacementPlanner {
    static final class Choice {final int x,y,width,height;final double score;Choice(int x,int y,int w,int h,double s){this.x=x;this.y=y;width=w;height=h;score=s;}}
    static Choice choose(int[] luma,int width,int height,int desiredHeight,int currentX,int currentY,int currentW,int currentH){
        if(width<40||height<60||luma.length!=width*height)throw new IllegalArgumentException("Invalid capture dimensions");
        int top=Math.max(8,height/20),bottom=height-Math.max(14,height/9),margin=Math.max(3,width/60);
        int large=Math.min(desiredHeight,(bottom-top)/2),small=Math.max(30,Math.round(large*.7f));Choice best=null;
        for(int h:new int[]{large,small}){int w=Math.max(20,Math.round(h*.72f));if(w>width-2*margin)continue;
            for(int side=0;side<2;side++)for(int slot=0;slot<6;slot++){
                int x=side==0?margin:width-margin-w,y=top+(bottom-top-h)*slot/5;
                double score=score(luma,width,height,x,y,w,h,currentX,currentY,currentW,currentH);
                score+=(h<large?1.5:0); // Prefer readable size unless the smaller region is materially clearer.
                score+=Math.hypot(x-currentX,y-currentY)/Math.max(width,height)*1.2;
                if(best==null||score<best.score)best=new Choice(x,y,w,h,score);
            }
        }
        if(best==null)return new Choice(margin,top,20,30,Double.MAX_VALUE);
        if(currentW>0&&currentH>0&&currentX>=0&&currentY>=top&&currentX+currentW<width&&currentY+currentH<bottom){
            double current=score(luma,width,height,currentX,currentY,currentW,currentH,currentX,currentY,currentW,currentH);
            if(current<=best.score*1.18+2)return new Choice(currentX,currentY,currentW,currentH,current);
        }
        return best;
    }
    private static double score(int[] data,int w,int h,int x,int y,int rw,int rh,int cx,int cy,int cw,int ch){
        double sum=0,edge=0,square=0;int count=0;
        for(int j=Math.max(1,y);j<Math.min(h-1,y+rh);j+=2)for(int i=Math.max(1,x);i<Math.min(w-1,x+rw);i+=2){
            // Ignore the central body of our own character, retaining surrounding pixels for evidence.
            if(i>cx+cw*.27&&i<cx+cw*.73&&j>cy+ch*.08&&j<cy+ch*.94)continue;
            int v=data[j*w+i];sum+=v;square+=v*v;edge+=Math.abs(v-data[j*w+i+1])+Math.abs(v-data[(j+1)*w+i]);count++;
        }
        if(count<10)return 1000;
        double mean=sum/count,variance=Math.max(0,square/count-mean*mean);
        return edge/count+Math.sqrt(variance)*.2;
    }
}
