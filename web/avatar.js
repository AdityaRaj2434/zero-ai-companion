import * as THREE from 'three';
import {GLTFLoader} from 'three/addons/loaders/GLTFLoader.js';
import {VRMLoaderPlugin,VRMUtils} from '@pixiv/three-vrm';
import {poseAt,GESTURES} from './motion.js';

const container=document.getElementById('rigged-avatar');
if(container){
  let targetLevel=0,level=0,mode='idle',vrm,last=performance.now(),elapsed=0,nextBlink=2.4,blinkUntil=0;
  const reduced=matchMedia('(prefers-reduced-motion: reduce)').matches;
  let motion=!reduced,sitting=false,playful=true,gesture='wave',gestureStart=0,gestureDuration=3.5,nextGesture=7,latestPose=null;
  const error=document.getElementById('avatar-status');
  const scene=new THREE.Scene();
  let renderer;
  try{renderer=new THREE.WebGLRenderer({alpha:true,antialias:true,powerPreference:'low-power'});}
  catch(e){if(error)error.textContent='3D requires an updated Android System WebView.';throw e;}
  renderer.setPixelRatio(Math.min(devicePixelRatio,1.5));renderer.setClearColor(0x000000,0);
  renderer.outputColorSpace=THREE.SRGBColorSpace;
  container.append(renderer.domElement);
  const camera=new THREE.PerspectiveCamera(30,1,.05,30);
  const light=new THREE.DirectionalLight(0xfff3ef,1.8);light.position.set(1,2,3);scene.add(light);
  scene.add(new THREE.AmbientLight(0xe1eaff,.6));
  const fill=new THREE.DirectionalLight(0xb9d8ff,.5);fill.position.set(-2,1,-1);scene.add(fill);
  const gaze=new THREE.Object3D();scene.add(gaze);
  const overlay=document.body.dataset.view==='overlay';
  function resize(){const w=container.clientWidth,h=container.clientHeight;if(!w||!h)return;renderer.setSize(w,h,false);camera.aspect=w/h;camera.updateProjectionMatrix();}
  new ResizeObserver(resize).observe(container);resize();
  const loader=new GLTFLoader();loader.register(parser=>new VRMLoaderPlugin(parser));
  loader.load('avatar/companion.vrm',gltf=>{
    vrm=gltf.userData.vrm;VRMUtils.removeUnnecessaryVertices(gltf.scene);VRMUtils.combineSkeletons(gltf.scene);VRMUtils.rotateVRM0(vrm);
    vrm.scene.traverse(obj=>{obj.frustumCulled=false;});scene.add(vrm.scene);
    const box=new THREE.Box3().setFromObject(vrm.scene),height=box.max.y-box.min.y;
    const head=vrm.humanoid.getNormalizedBoneNode('head');const headPos=head.getWorldPosition(new THREE.Vector3());
    camera.position.set(0,overlay?height*.58:headPos.y-.1,overlay?height*2.22:1.50);
    camera.lookAt(0,overlay?height*.52:headPos.y-.14,0);
    gaze.position.set(0,headPos.y,3);if(vrm.lookAt)vrm.lookAt.target=gaze;
    if(error)error.hidden=true;
    document.documentElement.dataset.avatarReady='true';
    if(window.ZeroAvatarNative)window.ZeroAvatarNative.ready();
  },undefined,()=>{if(error)error.textContent='The 3D character could not load. Try reopening Zero.';document.documentElement.dataset.avatarReady='error';});
  const targetRotation=new THREE.Quaternion(),targetEuler=new THREE.Euler(),targetPosition=new THREE.Vector3();let blend=1;
  function bone(name,x,y,z){const n=vrm.humanoid.getNormalizedBoneNode(name);if(n){targetEuler.set(x,y,z);targetRotation.setFromEuler(targetEuler);n.quaternion.slerp(targetRotation,blend);}}
  function startGesture(name){if(!GESTURES.includes(name)||!motion)return;gesture=name;gestureStart=elapsed;gestureDuration=name==='dance'?6:name==='stretch'?5:3.5;nextGesture=elapsed+gestureDuration+4+Math.random()*5;}
  window.ZeroAvatar={
    update(value,state,seated,active){targetLevel=Math.max(0,Math.min(1,Number(value)||0));mode=state||'idle';if(typeof seated==='boolean')sitting=seated;if(typeof active==='boolean')playful=active;},
    motion(value){motion=!!value&&!reduced;},gesture:startGesture,
    ready(){return !!vrm;},
    inspect(){return vrm?{meshes:vrm.scene.children.length,head:!!vrm.humanoid.getNormalizedBoneNode('head'),mouth:!!vrm.expressionManager.getExpression('aa'),gesture,sitting,pose:latestPose,transparent:renderer.getClearAlpha()===0}:null;}
  };
  function frame(now){requestAnimationFrame(frame);if(now-last<32)return;const clockDt=Math.min((now-last)/1000,.25),dt=Math.min(clockDt,.05);last=now;if(document.hidden||!container.clientWidth||!container.clientHeight)return;elapsed+=clockDt;blend=1-Math.exp(-clockDt*7);
    if(vrm){
      level+=(targetLevel-level)*Math.min(1,dt*18);
      const speaking=mode==='speaking'||level>.04;
      const em=vrm.expressionManager;
      if(elapsed>nextBlink){blinkUntil=elapsed+.16;nextBlink=elapsed+2.7+Math.random()*3;}
      const blink=elapsed<blinkUntil?Math.sin(Math.PI*(1-(blinkUntil-elapsed)/.16)):0;
      em.setValue('blink',Math.max(0,blink));
      em.setValue('aa',level*.78);em.setValue('ih',level*(.1+.14*Math.sin(elapsed*11)));em.setValue('ou',level*(.12+.12*Math.cos(elapsed*8)));
      em.setValue('happy',speaking?.12:.22);
      if(motion&&playful&&elapsed>nextGesture)startGesture(GESTURES[Math.floor(Math.random()*GESTURES.length)]);
      let progress=(elapsed-gestureStart)/gestureDuration;if(progress>=1){gesture='';progress=0;}
      const pose=poseAt(elapsed,gesture,progress,{sitting,playful,speaking,reduced:!motion});latestPose=pose;
      for(const [name,rotation] of Object.entries(pose))if(Array.isArray(rotation)&&name!=='offset')bone(name,...rotation);
      targetPosition.set(...pose.offset);vrm.scene.position.lerp(targetPosition,blend);vrm.scene.rotation.y+=(pose.turn+(sitting?-.48:0)-vrm.scene.rotation.y)*blend;
      gaze.position.x=motion?Math.sin(elapsed*.32)*.17:0;
      vrm.update(dt);
    }
    renderer.render(scene,camera);
  }
  requestAnimationFrame(frame);
}
