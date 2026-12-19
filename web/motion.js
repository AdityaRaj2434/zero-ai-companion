// Deterministic pose generation: full-body motion is testable without WebGL or a provider.
export const GESTURES=['wave','stretch','hop','step','dance','look'];
export function poseAt(t,gesture='',progress=0,{sitting=false,playful=true,speaking=false,reduced=false}={}){
  const p={hips:[0,0,0],spine:[0,0,0],chest:[0,0,0],neck:[0,0,0],head:[0,0,0],leftUpperArm:[0,0,-1.25],rightUpperArm:[0,0,1.25],leftLowerArm:[-.12,0,.12],rightLowerArm:[-.12,0,-.12],leftUpperLeg:[0,0,0],rightUpperLeg:[0,0,0],leftLowerLeg:[0,0,0],rightLowerLeg:[0,0,0],leftFoot:[0,0,0],rightFoot:[0,0,0],offset:[0,0,0],turn:0};
  if(sitting){p.leftUpperLeg=[-1.35,0,-.08];p.rightUpperLeg=[-1.35,0,.08];p.leftLowerLeg=[1.4,0,0];p.rightLowerLeg=[1.4,0,0];p.offset[1]=-.2;}
  if(reduced)return p;
  const energy=playful?1:.25;
  p.head=[Math.sin(t*.9)*.025,Math.sin(t*.4)*.07,Math.sin(t*.6)*.035*energy];
  p.chest=[Math.sin(t*1.4)*.012,Math.sin(t*.6)*.02,Math.sin(t*.8)*.014*energy];
  if(sitting){p.leftLowerLeg[0]+=.13*Math.sin(t*2);p.rightLowerLeg[0]+=.13*Math.sin(t*2+1.5);p.leftFoot[0]=.08*Math.sin(t*2);p.rightFoot[0]=.08*Math.sin(t*2+1.5);}
  else {p.hips[2]=Math.sin(t*.7)*.025*energy;p.leftUpperLeg[2]=-p.hips[2]*.6;p.rightUpperLeg[2]=-p.hips[2]*.6;}
  if(speaking){p.rightLowerArm[0]-=.2+.13*Math.sin(t*2.8);p.rightUpperArm[2]-=.12;p.head[0]+=.04*Math.sin(t*3);}
  const a=Math.sin(Math.PI*Math.max(0,Math.min(1,progress)))**2;
  if(a<1e-6)return p;
  if(gesture==='wave'){p.rightUpperArm=[-.15*a,0,1.25-2.1*a];p.rightLowerArm=[-.12+.02*a,0,-.12-.7*a-.3*a*Math.sin(t*8)];p.head[2]+=.14*a;}
  if(gesture==='stretch'){p.leftUpperArm=[0,0,-1.25+2.4*a];p.rightUpperArm=[0,0,1.25-2.4*a];p.chest[0]-=.07*a;p.head[0]-=.13*a;}
  if(gesture==='look'){p.hips[1]=.3*a;p.head[1]+=.45*a;p.head[2]+=.1*a;p.leftLowerArm[0]-=.35*a;}
  if(!sitting&&gesture==='hop'){p.offset[1]=.09*a*Math.abs(Math.sin(progress*Math.PI*3));p.leftUpperLeg[0]=-.18*a;p.rightUpperLeg[0]=-.18*a;p.leftLowerLeg[0]=.28*a;p.rightLowerLeg[0]=.28*a;p.leftUpperArm[2]+=.45*a;p.rightUpperArm[2]-=.45*a;}
  if(!sitting&&(gesture==='step'||gesture==='dance')){
    const beat=Math.sin(t*(gesture==='dance'?4.5:3.5));p.offset[0]=.055*a*beat;p.offset[1]=.014*a*Math.abs(beat);p.hips[2]=.09*a*beat;p.turn=.22*a*Math.sin(t*2);
    p.leftUpperLeg=[-.2*a*beat,0,-.07*a];p.rightUpperLeg=[.2*a*beat,0,.07*a];p.leftLowerLeg[0]=.25*a*Math.max(0,beat);p.rightLowerLeg[0]=.25*a*Math.max(0,-beat);
    p.leftUpperArm=[.35*a*beat,0,-1.25+.75*a];p.rightUpperArm=[-.35*a*beat,0,1.25-.75*a];p.leftLowerArm[0]=-.12-.5*a;p.rightLowerArm[0]=-.12-.5*a;p.head[2]-=.1*a*beat;
  }
  return p;
}
