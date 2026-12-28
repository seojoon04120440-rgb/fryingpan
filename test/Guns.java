package rctest;
import static rctest.T.*; import static rctest.Stride.*;
import com.chromeware.cyberware.*; import kr.retrochrome.*; import kr.retrochrome.strider.*; import kr.retrochrome.shotgun.*; import kr.retrochrome.jaw.*; import kr.retrochrome.tail.Tail;
import com.tacz.guns.api.item.*; import com.tacz.guns.api.item.builder.*;
import net.minecraft.core.*; import net.minecraft.core.registries.*; import net.minecraft.resources.*; import net.minecraft.server.level.ServerPlayer; import net.minecraft.world.entity.*; import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.*; import net.minecraft.world.level.block.*; import net.minecraft.world.phys.*; import net.neoforged.neoforge.common.NeoForge;
class Guns {
  static final HumanoidArm R=HumanoidArm.RIGHT,L=HumanoidArm.LEFT; static LivingEntity z; static float h; static int broke,shots; static double sp0,spMin; static float pitch; static long tl;
  static Item id(String s){ return BuiltInRegistries.ITEM.get(ResourceLocation.parse(s)); }
  static ItemStack ammo(int n){ return AmmoItemBuilder.create().setId(ResourceLocation.parse("tacz:12g")).setCount(n).build(); }
  static int s(HumanoidArm a){ return Shotgun.barrel(mc().player,a).shells(); }
  static int ss(ServerPlayer p,HumanoidArm a){ return Shotgun.barrel(p,a).shells(); }
  static void press(HumanoidArm a){ step(0,()->net.minecraft.client.KeyMapping.click((a==R?mc().options.keyAttack:mc().options.keyUse).getKey())); }
  static void full(){ srv(1,p->{ var f=new Shotgun.Barrel(Shotgun.out(p,R),2,-1000,-1); var g=new Shotgun.Barrel(Shotgun.out(p,L),2,-1000,-1); p.setData(Shotgun.STATE,new Shotgun.Pair(g,f)); }); step(3,()->{}); }
  static void husk(double zz){ srv(2,p->{ if(z!=null) z.discard(); z=mob(p,EntityType.HUSK,0.5,Y,zz,false); z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400); z.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); z.setHealth(400); h=400; }); step(6,()->{}); }
  static float dmg(){ float d=h-z.getHealth(); h=z.getHealth(); return d; }
  static void watch(int n){ step(0,()->{broke=0;spMin=9;}); for(int i=0;i<n;i++) step(0,()->{ if(cm()==Strides.Mode.NONE) broke++; spMin=Math.min(spMin,mc().player.getDeltaMovement().horizontalDistance()); }); }
  static void shots(String n){ srv(1,p->p.setData(Shotgun.STATE,new Shotgun.Pair(new Shotgun.Barrel(false,2,-1000,-1),new Shotgun.Barrel(false,2,-1000,-1)))); side(12,n+"_fold",55,1.9,0.3,1.0); srv(12,p->ArmControls.toggle(p)); side(2,n+"_out",48,1.9,0.3,1.0); side(2,n+"_front",12,2.0,0.5,1.0); side(2,n+"_side",92,1.9,0.4,1.0); view(2,n+"_first"); step(1,()->face(0,0)); press(R); step(3,()->{}); side(6,n+"_aim",70,2.2,0.5,1.2); step(1,()->face(0,0)); press(R); step(18,()->{}); side(1,n+"_load",35,1.7,0.8,1.1); step(35,()->{}); run(30); side(1,n+"_run",60,2.2,0.7,0.6); step(1,()->keys(false,false)); step(15,()->{}); srv(8,p->ArmControls.toggle(p)); tp(0.5,Y,0.5,0,0); }
  static void look(){ NeoForge.EVENT_BUS.addListener(Stride::pre); NeoForge.EVENT_BUS.addListener(Stride::post); step(20,()->{mc().setScreen(null);Paint.smiley();});
    srv(40,p->{ p.serverLevel().setDayTime(3000); clear(p); for(int x=-6;x<=6;x++) for(int k=-10;k<=60;k++) p.serverLevel().setBlock(new BlockPos(x,Y-1,k),Blocks.STONE.defaultBlockState(),2); put(p,it(Retro.ARM_SHOTGUN)); put(p,it(Retro.ARM_SHOTGUN)); put(p,it(Retro.MANTID_STRIDERS)); p.getInventory().clearContent(); ItemStack x=new ItemStack(id("tacz:ammo_box")); ((IAmmoBox)x.getItem()).setCreative(x,true); p.getInventory().add(x); }); tp(0.5,Y,0.5,0,0);
    shots("p"); srv(2,p->{ com.chromeware.body.CyberLimbs.install(p,com.chromeware.body.BodyPart.LEFT_ARM); com.chromeware.body.CyberLimbs.install(p,com.chromeware.body.BodyPart.RIGHT_ARM); p.setData(PlayerData.IMPLANT_COLORS,Paint.arms()); }); srv(5,p->log("arms "+Shotgun.installed(p,R)+Shotgun.installed(p,L))); srv(2,p->{ if(!Shotgun.installed(p,R)){ var o=p.getInventory().getItem(0); put(p,it(Retro.ARM_SHOTGUN)); put(p,it(Retro.ARM_SHOTGUN)); p.getInventory().setItem(0,o);} }); shots("w"); }
  static void first(){ NeoForge.EVENT_BUS.addListener(Stride::pre); NeoForge.EVENT_BUS.addListener(Stride::post); step(20,()->{mc().setScreen(null);Paint.smiley();});
    srv(40,p->{ p.serverLevel().setDayTime(3000); clear(p); put(p,it(Retro.ARM_SHOTGUN)); put(p,it(Retro.ARM_SHOTGUN)); p.getInventory().clearContent(); p.setData(Shotgun.STATE,new Shotgun.Pair(new Shotgun.Barrel(false,2,-1000,-1),new Shotgun.Barrel(false,2,-1000,-1))); ItemStack x=new ItemStack(id("tacz:ammo_box")); ((IAmmoBox)x.getItem()).setCreative(x,true); p.getInventory().add(x); ArmControls.toggle(p); });
    tp(0.5,Y,0.5,0,0); step(5,()->face(0,0)); for(int i=0;i<62;i++){ int k=i; step(0,()->{ if(k==4||k==14) net.minecraft.client.KeyMapping.click(mc().options.keyAttack.getKey()); want="fp%03d".formatted(k); cam=null; }); } step(3,()->{}); }
  static void plan(){
    NeoForge.EVENT_BUS.addListener(Stride::pre); NeoForge.EVENT_BUS.addListener(Stride::post);
    step(20,()->mc().setScreen(null));
    srv(40,p->{ var l=p.serverLevel(); l.setDayTime(3000); for(int x=-6;x<=6;x++) for(int k=-10;k<=90;k++) l.setBlock(new BlockPos(x,Y-1,k),((x+k)&1)==0?Blocks.SMOOTH_STONE.defaultBlockState():Blocks.POLISHED_ANDESITE.defaultBlockState(),2);
      clear(p); p.teleportTo(l,0.5,Y,0.5,0,0); });
    step(1,()->Paint.smiley());
    srv(3,p->{ int c=CyberwareCapacity.used(p); put(p,it(Retro.ARM_SHOTGUN)); check("one arm",Shotgun.installed(p,R)!=Shotgun.installed(p,L),Shotgun.installed(p,R)); put(p,it(Retro.ARM_SHOTGUN)); check("both arms",Shotgun.installed(p,R)&&Shotgun.installed(p,L),""); check("capacity 20 each",CyberwareCapacity.used(p)-c==40,CyberwareCapacity.used(p)-c);
      check("surgery",com.chromeware.surgery.Surgery.installable(it(Retro.ARM_SHOTGUN)),""); var o=p.server.getRecipeManager().byKey(RetroChrome.id("arm_shotgun")); check("recipe",o.isPresent(),""); check("cannot deploy a stranger",!Shotgun.out(p),""); });
    side(3,"g_fold",60,2.6,0.3,0.9);
    srv(3,p->ArmControls.toggle(p)); step(8,()->{}); step(1,()->check("arm key deploys both",Shotgun.out(mc().player,R)&&Shotgun.out(mc().player,L)&&ArmControls.anyDeployed(mc().player),""));
    side(2,"g_out",40,2.6,0.3,0.9); side(2,"g_back",150,2.6,0.5,0.9); view(2,"g_first");
    husk(4.5); press(R); step(3,()->{}); srv(1,p->check("empty barrel does nothing",dmg()==0&&ss(p,R)==0&&Shotgun.barrel(p,R).loading()<0,""));
    srv(1,p->p.getInventory().add(ammo(10))); step(10,()->{}); step(1,()->check("feeds by itself",Shotgun.barrel(mc().player,R).loading()>=0,Shotgun.barrel(mc().player,R)));
    view(8,"g_load1"); side(0,"g_load2",70,2.0,0.5,1.0); step(28,()->{}); srv(1,p->check("two shells per arm, 4 taken",ss(p,R)==2&&ss(p,L)==2&&p.getInventory().countItem(id("tacz:ammo"))==6,ss(p,R)+" "+ss(p,L)+" "+p.getInventory().countItem(id("tacz:ammo"))));
    step(1,()->pitch=mc().player.getXRot()); press(R); view(0,"g_shoot"); step(6,()->log("pitch "+pitch+" -> "+mc().player.getXRot()));
    srv(1,p->check("left click fires the right arm",ss(p,R)==1&&ss(p,L)==2&&h-z.getHealth()>5,ss(p,R)+" dmg "+dmg()));
    step(1,()->face(0,0)); press(L); step(5,()->{}); srv(1,p->check("right click fires the left arm",ss(p,R)==1&&ss(p,L)==1&&h-z.getHealth()>5,ss(p,L)+" dmg "+dmg()));
    step(1,()->face(0,0)); press(L); press(L); press(L); step(5,()->{}); srv(1,p->check("interval holds, left is empty",ss(p,L)==0,ss(p,L)+" dmg "+dmg()));
    step(1,()->check("left feeding",Shotgun.barrel(mc().player,L).loading()>=0,"")); step(1,()->face(0,0)); press(R); side(1,"g_other",40,2.6,0.4,0.9); step(5,()->{}); srv(1,p->check("other arm fires while feeding",ss(p,R)==0&&Shotgun.barrel(p,L).loading()>=0&&h-z.getHealth()>5,"dmg "+dmg()));
    step(50,()->{}); srv(1,p->check("all fed, 2 left",ss(p,R)==2&&ss(p,L)==2&&p.getInventory().countItem(id("tacz:ammo"))==2,p.getInventory().countItem(id("tacz:ammo"))));
    for(double d:new double[]{4.5,8.5,14.5,24.5}){ husk(d); step(1,()->face(0,0)); full(); press(R); step(12,()->{}); srv(1,p->log("range "+(d-0.5)+" dmg "+dmg())); }
    // 누르고 있어도 한 발
    husk(4.5); full(); step(1,()->{ mc().options.keyAttack.setDown(true); net.minecraft.client.KeyMapping.click(mc().options.keyAttack.getKey()); }); step(25,()->{}); step(1,()->{ mc().options.keyAttack.setDown(false); check("one shot per click",s(R)==1,s(R)); });
    // 탄약상자
    srv(1,p->{ p.getInventory().clearContent(); ItemStack x=new ItemStack(id("tacz:ammo_box")); var i=(IAmmoBox)x.getItem(); i.setAmmoId(x,ResourceLocation.parse("tacz:12g")); i.setAmmoCount(x,9); p.getInventory().add(x); });
    step(1,()->face(0,0)); press(R); step(60,()->{}); srv(1,p->{ ItemStack x=p.getInventory().items.stream().filter(q->q.getItem() instanceof IAmmoBox).findFirst().get(); check("ammo box is used",ss(p,R)==2&&((IAmmoBox)x.getItem()).getAmmoCount(x)==7,ss(p,R)+" box "+((IAmmoBox)x.getItem()).getAmmoCount(x)); p.getInventory().clearContent(); x=new ItemStack(id("tacz:ammo_box")); ((IAmmoBox)x.getItem()).setCreative(x,true); p.getInventory().add(x); });
    for(int k=0;k<2;k++){ press(R); step(9,()->{}); } step(50,()->{}); srv(1,p->check("creative box feeds and stays",ss(p,R)==2&&p.getInventory().countItem(id("tacz:ammo_box"))==1,ss(p,R)));
    // 주민, 접기
    srv(1,p->{ z.discard(); }); srv(3,p->ArmControls.toggle(p)); step(8,()->check("arm key folds",!Shotgun.out(mc().player),"")); srv(1,p->check("shells stay inside",ss(p,R)==2,ss(p,R)));
    // 총을 들면 접힘
    srv(3,p->ArmControls.toggle(p)); srv(5,p->{ p.getInventory().selected=0; p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,GunItemBuilder.create().setId(ResourceLocation.parse("tacz:ak47")).setAmmoCount(30).setFireMode(com.tacz.guns.api.item.gun.FireMode.SEMI).build()); }); srv(3,p->{ check("holding a gun folds it",!Shotgun.out(p),""); p.getInventory().clearContent(); });
    // 질주
    srv(1,p->{ put(p,it(Retro.MANTID_STRIDERS)); put(p,it(Retro.SCORPION_TAIL)); put(p,it(Retro.HOLO_MANDIBLES)); p.getInventory().clearContent(); ItemStack x=new ItemStack(id("tacz:ammo_box")); ((IAmmoBox)x.getItem()).setCreative(x,true); p.getInventory().add(x); ArmControls.toggle(p); });
    tp(0.5,Y,0.5,0,0); husk(4.5); full(); srv(1,p->tl=Tails.st(p).time()); press(R); step(16,()->{}); srv(1,p->{ check("tail and jaw rest while deployed",Tails.st(p).time()==tl&&ss(p,R)==1,Tails.st(p)); z.discard(); });
    full(); run(32); step(0,()->{check("gallop",cm()==Strides.Mode.GALLOP,cm()); sp0=mc().player.getDeltaMovement().horizontalDistance();}); side(1,"g_run",75,2.6,0.4,0.6); press(R); step(0,()->{want="g_runfire";cam=new double[]{75,2.6,0.4,0.6};}); watch(5); press(L); step(0,()->{want="g_runfire1";cam=null;}); watch(6);
    step(0,()->check("firing keeps the gallop",broke==0&&cm()==Strides.Mode.GALLOP&&s(R)==1&&s(L)==1&&spMin>sp0*.93,broke+" "+s(R)+s(L)+" speed "+sp0+" min "+spMin));
    step(0,()->mc().options.keyJump.setDown(true)); step(2,()->mc().options.keyJump.setDown(false)); step(1,()->check("in the air",cm()==Strides.Mode.LEAP,cm())); step(0,()->face(0,25)); press(R); step(0,()->{want="g_air";cam=new double[]{75,3.2,0.3,0.6};}); press(L); watch(40);
    step(0,()->{ check("lands back into the gallop",cm()==Strides.Mode.GALLOP&&broke==0&&s(R)==0|| cm()==Strides.Mode.GALLOP&&broke==0,cm()+" broke "+broke+" "+s(R)+s(L)); face(0,0); }); side(2,"g_runload",75,2.6,0.4,0.6); view(2,"g_runload1"); step(1,()->keys(false,false)); step(40,()->{});
    // 한쪽은 칼날
    srv(1,p->{ ArmControls.toggle(p); ArmImplants.set(p,L,ArmImplant.EMPTY); p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(CyberwareItems.MANTIS_BLADES.get())); Installing.installHeld(p); check("blade on the other arm",MantisImplant0(p),""); });
    srv(12,p->ArmControls.toggle(p)); tp(0.5,Y,0.5,0,0); husk(3.2); full(); side(1,"g_mix",20,2.6,0.4,0.9); view(1,"g_mix1"); press(R); step(6,()->{}); srv(1,p->check("shotgun with a blade",ss(p,R)==1&&dmg()>5,ss(p,R))); step(1,()->face(0,0)); press(L); step(14,()->{}); srv(1,p->{check("blade still slashes",ss(p,R)==1&&h-z.getHealth()>1,dmg()); z.discard();});
    // 꾸미기, 아이템
    step(5,()->Jei.show(it(Retro.ARM_SHOTGUN))); step(8,()->shot("jei_gun")); step(4,()->mc().setScreen(null));
    step(15,()->net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard.b"))); step(12,()->Paint.page("arm_shotgun",0)); step(30,()->shot("paint_gun1")); step(4,()->shot("paint_gun2")); step(4,()->mc().setScreen(null));
    // 움직이는 모습
    srv(3,p->{ com.chromeware.body.CyberLimbs.install(p,com.chromeware.body.BodyPart.LEFT_ARM); com.chromeware.body.CyberLimbs.install(p,com.chromeware.body.BodyPart.RIGHT_ARM); p.setData(PlayerData.IMPLANT_COLORS,Paint.arms()); });
    srv(1,p->{ ArmImplants.set(p,L,ArmImplant.EMPTY); put(p,it(Retro.ARM_SHOTGUN)); p.getInventory().clearContent(); ItemStack x=new ItemStack(id("tacz:ammo_box")); ((IAmmoBox)x.getItem()).setCreative(x,true); p.getInventory().add(x); p.setData(Shotgun.STATE,new Shotgun.Pair(new Shotgun.Barrel(false,2,-1000,-1),new Shotgun.Barrel(false,2,-1000,-1))); }); tp(0.5,Y,0.5,0,0);
    srv(0,p->ArmControls.toggle(p)); for(int i=0;i<76;i++){ int k=i; step(0,()->{ if(k==16||k==30) net.minecraft.client.KeyMapping.click(mc().options.keyAttack.getKey()); if(k==24) net.minecraft.client.KeyMapping.click(mc().options.keyUse.getKey()); want="gc%03d".formatted(k); cam=new double[]{38,2.7,0.4,0.95}; }); }
    step(1,()->face(0,0)); full(); step(0,()->keys(true,true)); for(int i=76;i<150;i++){ int k=i; step(0,()->{ if(k==112||k==126) net.minecraft.client.KeyMapping.click(mc().options.keyAttack.getKey()); if(k==119) net.minecraft.client.KeyMapping.click(mc().options.keyUse.getKey()); want="gc%03d".formatted(k); cam=new double[]{70,3.0,0.5,0.7}; }); } step(5,()->keys(false,false));
  }
  static boolean MantisImplant0(ServerPlayer p){ return com.chromeware.mantis.MantisImplant.installed(p,L)&&Shotgun.installed(p,R); }
}
