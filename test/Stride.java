package rctest;
import static rctest.T.*;
import com.chromeware.cyberware.*; import java.util.*; import java.util.function.*;
import kr.retrochrome.*; import kr.retrochrome.strider.*; import kr.retrochrome.client.strider.*;
import net.minecraft.client.*; import net.minecraft.core.*; import net.minecraft.server.level.*; import net.minecraft.util.Mth;
import net.minecraft.world.*; import net.minecraft.world.entity.*; import net.minecraft.world.entity.ai.attributes.*; import net.minecraft.world.entity.animal.*; import net.minecraft.world.entity.decoration.ArmorStand; import net.minecraft.world.entity.monster.*; import net.minecraft.world.entity.npc.*;
import net.minecraft.world.item.*; import net.minecraft.world.level.block.*; import net.minecraft.world.phys.*;
import net.neoforged.neoforge.client.event.*; import net.neoforged.neoforge.common.NeoForge;
class Stride {
  static String want; static double[] cam; static ArmorStand eye; static Entity old; static Vec3 a0; static double y0, best, t0; static int n0,n1; static LivingEntity prey; static float h0; static final int Y=-60;
  static boolean hud;
  static void pre(RenderFrameEvent.Pre e){ if(want==null||cam==null||mc().player==null) return; var p=mc().player; float f=mc().getTimer().getGameTimeDeltaPartialTick(true);
    Vec3 c=p.getPosition(f).add(0,cam[3],0); double r=Math.toRadians(p.getYRot()+cam[0]); Vec3 at=c.add(-Math.sin(r)*cam[1],cam[2],Math.cos(r)*cam[1]);
    if(eye==null||eye.level()!=mc().level) eye=new ArmorStand(mc().level,0,0,0); double eh=0; Vec3 to=c.subtract(at); float yaw=(float)(Mth.atan2(to.z,to.x)*57.2958)-90, pit=(float)-(Mth.atan2(to.y,Math.hypot(to.x,to.z))*57.2958);
    double ey=mc().gameRenderer.getMainCamera().getPosition().y; eye.moveTo(at.x,at.y-p.getEyeHeight(),at.z,yaw,pit); eye.setYHeadRot(yaw); eye.yHeadRotO=yaw; eye.setOldPosAndRot(); old=mc().getCameraEntity(); hud=mc().options.hideGui; mc().options.hideGui=true; mc().setCameraEntity(eye); }
  static void post(RenderFrameEvent.Post e){ if(want==null) return; String w=want; want=null; T.shot(w); if(cam!=null){ mc().setCameraEntity(mc().player); mc().options.hideGui=hud; cam=null; } }
  /** 옆/앞/뒤에서 찍기: 각도, 거리, 높이, 바라볼 높이 */
  static void side(int after,String n,double ang,double dist,double up,double mid){ step(after,()->{want=n;cam=new double[]{ang,dist,up,mid};}); }
  static void view(int after,String n){ step(after,()->{want=n;cam=null;}); }
  static void keys(boolean w,boolean s){ mc().options.keyUp.setDown(w); mc().options.keySprint.setDown(s); }
  static void face(float yaw,float pit){ var p=mc().player; p.setYRot(yaw); p.yRotO=yaw; p.setXRot(pit); p.xRotO=pit; }
  static Strides.Mode cm(){return StrideControl.state().mode();}
  static void tp(double x,double y,double z,float yaw,float pit){ srv(3,p->p.teleportTo(p.serverLevel(),x,y,z,yaw,pit)); step(1,()->{keys(false,false);mc().options.keyJump.setDown(false);mc().options.keyAttack.setDown(false);mc().player.setDeltaMovement(Vec3.ZERO);face(yaw,pit);}); step(12,()->{}); }
  static void run(int ticks){ step(1,()->keys(true,true)); for(int i=0;i<ticks;i++) step(0,()->{}); }
  static void click(){ step(0,()->net.minecraft.client.KeyMapping.click(mc().options.keyAttack.getKey())); }
  static void jump(){ step(2,()->mc().options.keyJump.setDown(true)); step(0,()->mc().options.keyJump.setDown(false)); }
  static <E extends Mob> E mob(ServerPlayer p,EntityType<E> t,double x,double y,double z,boolean ai){ E m=t.create(p.serverLevel()); m.setNoAi(!ai); m.moveTo(x,y,z,180,0); m.setPersistenceRequired(); p.serverLevel().addFreshEntity(m); return m; }
  static void arm(){
    NeoForge.EVENT_BUS.addListener(Stride::pre); NeoForge.EVENT_BUS.addListener(Stride::post); step(20,()->mc().setScreen(null));
    srv(40,p->{ p.serverLevel().setDayTime(3000); clear(p); put(p,it(Retro.MANTID_STRIDERS)); p.teleportTo(p.serverLevel(),0.5,Y,0.5,0,0); });
    srv(3,p->{ put(p,CyberwareItems.MANTIS_BLADES.toStack()); p.getInventory().clearContent(); }); srv(3,p->com.chromeware.mantis.MantisImplant.toggle(p));
    for(boolean left:new boolean[]{true,false}){ String n=left?"left click":"right click";
      tp(0.5,Y,8.5,0,0); srv(1,p->{ check("deployed",com.chromeware.mantis.MantisImplant.deployed(p),""); prey=mob(p,EntityType.PILLAGER,0.5,Y,41.5,false); prey.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100); prey.setHealth(100); n0=0; n1=0; });
      run(20); for(int i=0;i<70;i++) step(0,()->{ var o=mc().options; var k=left?o.keyAttack:o.keyUse; o.keyJump.setDown(cm()==Strides.Mode.GALLOP&&mc().player.getZ()>29&&n0==0); if(cm()==Strides.Mode.LEAP&&n0==0){ n0=1; k.setDown(true); net.minecraft.client.KeyMapping.click(k.getKey()); } else if(n0==1&&++n1==4) k.setDown(false); if(cm()==Strides.Mode.POUNCE&&n0<20){ n0++; if(n0==12&&left){want="d_pounce";cam=new double[]{75,2.6,0.5,0.8};} } });
      step(0,()->keys(false,false)); srv(2,p->{ check("pounce with blades out, "+n,100-prey.getHealth()>20&&prey.getData(Strides.TOPPLED)>0,100-prey.getHealth()); prey.discard(); }); }
    step(5,()->keys(false,false));
  }
  static void plan(){
    NeoForge.EVENT_BUS.addListener(Stride::pre); NeoForge.EVENT_BUS.addListener(Stride::post);
    step(20,()->mc().setScreen(null));
    srv(40,p->{ var l=p.serverLevel(); l.setDayTime(3000);
      for(int x=-6;x<=6;x++) for(int z=-10;z<=90;z++) l.setBlock(new BlockPos(x,Y-1,z),((x+z)&1)==0?Blocks.SMOOTH_STONE.defaultBlockState():Blocks.POLISHED_ANDESITE.defaultBlockState(),2);
      for(int x=-6;x<=6;x++) for(int y=0;y<14;y++) for(int z=60;z<64;z++) l.setBlock(new BlockPos(x,Y+y,z),y%4==3?Blocks.CHISELED_STONE_BRICKS.defaultBlockState():Blocks.STONE_BRICKS.defaultBlockState(),2);
      for(int x=20;x<=26;x++) for(int z=0;z<40;z++) l.setBlock(new BlockPos(x,Y-1+Math.max(0,(z-15)/3),z),Blocks.OAK_PLANKS.defaultBlockState(),2);
      for(int z=0;z<50;z++) for(int y=0;y<9;y++) l.setBlock(new BlockPos(-20,Y+y,z),Blocks.DEEPSLATE_TILES.defaultBlockState(),2);
      clear(p); put(p,it(Retro.MANTID_STRIDERS)); p.teleportTo(l,0.5,Y,0.5,0,0); });
    srv(5,p->{ check("installed",Retro.MANTID_STRIDERS.active(p),""); check("client sees it",Retro.MANTID_STRIDERS.active(mc().player),""); p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD)); });
    side(3,"st_side",90,2.6,0.2,0.8); side(3,"st_front",25,2.6,0.4,0.8); side(3,"st_legs",50,1.5,0.1,0.4); side(3,"st_back",160,2.6,0.4,0.8);
    step(1,()->keys(true,false)); step(10,()->{}); side(2,"walk1",90,2.6,0.2,0.8); side(2,"walk2",90,2.6,0.2,0.8); side(2,"walk3",90,2.6,0.2,0.8); step(1,()->check("walking stays upright",cm()==Strides.Mode.NONE,cm()));
    tp(0.5,Y,0.5,0,0);
    step(1,()->{keys(true,true);n0=0;t0=mc().player.tickCount;}); for(int i=0;i<16;i++) step(0,()->{ if(cm()==Strides.Mode.GALLOP) n0++; });
    step(0,()->check("no gallop before ~1 s",n0==0,n0)); step(8,()->{});
    srv(1,p->check("gallop after ~1 s",Strides.mode(p)==Strides.Mode.GALLOP&&cm()==Strides.Mode.GALLOP,Strides.mode(p)+"/"+cm()));
    step(1,()->{var p=mc().player; check("low hitbox",Math.abs(p.getBbHeight()-1.5)<.05&&p.getEyeHeight()<1.1,p.getBbHeight()+" eye "+p.getEyeHeight());});
    side(2,"g_side1",90,1.9,0.3,0.6); side(1,"g_side2",90,1.9,0.3,0.6); side(1,"g_front",25,1.9,0.6,0.6); side(1,"g_back",150,1.9,1.0,0.6); view(1,"g_first1"); view(2,"g_first2");
    tp(0.5,Y,0.5,0,0); run(65); step(1,()->{a0=mc().player.position();t0=mc().player.tickCount;}); step(8,()->{}); step(0,()->{ double v=mc().player.position().subtract(a0).horizontalDistance()/(mc().player.tickCount-t0)*20; check("top speed",v>12&&v<17,v); });
    step(1,()->{}); 
    // 들었던 검으로 공격하면 바로 일어난다
    tp(0.5,Y,0.5,0,0); run(30); step(0,()->check("galloping",cm()==Strides.Mode.GALLOP,cm())); step(3,()->mc().options.keyAttack.setDown(true)); step(0,()->check("attack stands up",cm()==Strides.Mode.NONE,cm())); step(1,()->mc().options.keyAttack.setDown(false)); step(24,()->{}); step(0,()->check("gallops again after 1 s",cm()==Strides.Mode.GALLOP,cm()));
    step(1,()->keys(false,false)); step(1,()->{}); step(4,()->{}); side(1,"brake",60,2,0.4,0.6); step(12,()->{}); step(0,()->check("letting go stands up",cm()==Strides.Mode.NONE&&mc().player.getBbHeight()>1.7,cm()+" "+mc().player.getBbHeight()));
    srv(2,p->check("speed boost gone",p.getAttributeValue(Attributes.MOVEMENT_SPEED)<0.11&&p.getAttributeValue(Attributes.STEP_HEIGHT)<0.7,p.getAttributeValue(Attributes.MOVEMENT_SPEED)+" "+p.getAttributeValue(Attributes.STEP_HEIGHT)));
    // 한 칸 계단
    tp(23.5,Y,2.5,0,0); run(62); step(0,()->check("runs up blocks without jumping",mc().player.getY()>=Y+4,mc().player.getY()-Y+" "+cm()));
    // 정면 벽
    tp(0.5,Y,40.5,0,0); run(20); for(int i=0;i<45;i++) step(0,()->{ if(cm()==Strides.Mode.WALL) n0=1000; }); step(0,()->check("wall run starts",n0>=1000,cm()+" "+mc().player.position()));
    tp(0.5,Y,40.5,0,0); step(0,()->best=-99); run(40); for(int i=0;i<75;i++){ step(0,()->best=Math.max(best,mc().player.getY()-Y)); step(0,()->{ if(cm()==Strides.Mode.WALL){ n1++; if(n1==5){want="w_side";cam=new double[]{90,2.3,0.2,0.7};} if(n1==8){want="w_back";cam=new double[]{150,2.4,0.6,0.7};} if(n1==11) want="w_first"; } }); }
    step(0,()->check("climbs over a 14 block wall",best>=14,best+" "+cm()));
    srv(5,p->check("no fall damage",p.getHealth()==20,p.getHealth()));
    // 옆 벽 따라 달리기
    tp(-17.5,Y,2.5,0,0); run(26); step(0,()->face(35,-10)); step(9,()->{}); step(0,()->{a0=mc().player.position(); log("side wall "+cm()+" "+a0);}); side(1,"w_along",200,2.4,0.3,0.7); view(1,"w_along_first"); step(6,()->{}); step(0,()->check("runs along a wall",cm()==Strides.Mode.WALL&&mc().player.getZ()-a0.z>2,cm()+" "+mc().player.position().subtract(a0)));
    step(1,()->{a0=mc().player.position();face(-90,0);}); jump(); step(0,()->check("jumps off the wall",cm()==Strides.Mode.LEAP||mc().player.getX()>a0.x+0.5,cm()+" "+mc().player.getX())); step(15,()->{});
    // 도약
    tp(0.5,Y,0.5,0,0); run(45); step(0,()->{a0=mc().player.position();y0=0;}); jump(); step(0,()->check("leap",cm()==Strides.Mode.LEAP,cm())); side(1,"l_up",90,2.3,0.2,0.7); view(1,"l_first"); step(3,()->{}); side(1,"l_mid",90,2.3,0.2,0.7); step(1,()->{}); side(1,"l_down",90,2.3,0.2,0.7); step(0,()->y0=mc().player.position().subtract(a0).horizontalDistance());
    for(int i=0;i<30;i++) step(0,()->{ if(cm()==Strides.Mode.LEAP) y0=mc().player.position().subtract(a0).horizontalDistance(); }); step(0,()->check("leap 8-18 blocks",y0>8&&y0<18,y0));
    // 덮치기
    srv(5,p->{ prey=mob(p,EntityType.IRON_GOLEM,0.5,Y,40.5,false); h0=prey.getHealth(); });
    tp(0.5,Y,8.5,0,0); srv(1,p->{ prey.discard(); prey=mob(p,EntityType.PILLAGER,0.5,Y,41.5,true); prey.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60); prey.setHealth(60); ((Mob)prey).getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0); h0=60; });
    run(20); for(int i=0;i<60;i++) step(0,()->{ var p=mc().player; if(cm()==Strides.Mode.GALLOP&&p.getZ()>29){ mc().options.keyJump.setDown(true);} else mc().options.keyJump.setDown(false); if(cm()==Strides.Mode.LEAP&&n0<5000){ n0=5000; } else if(cm()==Strides.Mode.LEAP&&n0==5000){ net.minecraft.client.KeyMapping.click(mc().options.keyAttack.getKey()); n0=5001; } if(cm()==Strides.Mode.POUNCE&&n0<5030){ n0++; if(n0==5012){want="p_slash";cam=new double[]{75,2.6,0.5,0.8};} if(n0==5004){want="p_fly";cam=new double[]{90,2.6,0.4,0.8};} if(n0==5014){want="p_first";} } });
    srv(3,p->{ check("pounce hits",prey.getHealth()<=60-9-9&&prey.getHealth()>=60-22,"60 -> "+prey.getHealth()+" n0="+n0); check("knocked down",Strides.toppled(prey)||prey.getData(Strides.TOPPLED)>0,prey.getData(Strides.TOPPLED)); check("unhurt",p.getHealth()==20,p.getHealth()); });
    step(5,()->{}); srv(5,p->prey.discard());
    // 건드리면 안 되는 상대
    srv(2,p->{ var v=mob(p,EntityType.VILLAGER,2.5,Y,4.5,false); var w=mob(p,EntityType.WOLF,3.5,Y,4.5,false); w.tame(p); var z=mob(p,EntityType.ZOMBIE,-2.5,Y,4.5,false); var g=mob(p,EntityType.WOLF,4.5,Y,4.5,false);
      check("villager is not prey",!Strides.prey(p,v),""); check("own pet is not prey",!Strides.prey(p,w),""); check("zombie is prey",Strides.prey(p,z),""); check("wild wolf is prey",Strides.prey(p,g),""); v.discard();w.discard();z.discard();g.discard(); });
    // 맨티스 블레이드
    srv(3,p->{ put(p,CyberwareItems.MANTIS_BLADES.toStack()); log("mantis "+ArmImplants.has(p,s->s.is(CyberwareItems.MANTIS_BLADES))); p.getInventory().clearContent(); });
    tp(0.5,Y,0.5,0,0); step(20,()->{}); side(1,"m_stand",40,2.6,0.3,0.8); run(32); side(1,"m_side",90,1.9,0.3,0.6); side(1,"m_front",30,1.9,0.6,0.6); view(1,"m_first");
    tp(0.5,Y,40.5,0,0); step(0,()->best=-99); run(40); for(int i=0;i<80;i++) step(0,()->best=Math.max(best,mc().player.getY()-Y)); step(0,()->check("wall run with mantis blades",best>=14,best+" "+cm()));
    srv(3,p->{ prey=mob(p,EntityType.IRON_GOLEM,0.5,Y,12.5,false); }); tp(0.5,Y,0.5,0,0); step(1,()->{}); srv(1,p->prey.discard());
    // 낮은 천장, 6칸 방
    srv(5,p->{ var l=p.serverLevel(); for(int x=40;x<=46;x++) for(int z=0;z<=30;z++){ l.setBlock(new BlockPos(x,Y+3,z),Blocks.OAK_PLANKS.defaultBlockState(),2); for(int y=0;y<7;y++) if(z==30) l.setBlock(new BlockPos(x,Y+y,z),Blocks.STONE_BRICKS.defaultBlockState(),2); } 
      for(int x=50;x<=56;x++) for(int z=0;z<=30;z++){ l.setBlock(new BlockPos(x,Y+6,z),Blocks.OAK_PLANKS.defaultBlockState(),2); for(int y=0;y<7;y++) if(z==30) l.setBlock(new BlockPos(x,Y+y,z),Blocks.STONE_BRICKS.defaultBlockState(),2); } });
    tp(43.5,Y,6.5,0,0); step(0,()->{n0=0;n1=0;}); run(26); for(int i=0;i<60;i++) step(0,()->{ if(cm()==Strides.Mode.WALL) n0++; if(cm()==Strides.Mode.GALLOP) n1++; }); step(0,()->check("no wall run in a 3 high room",n0==0&&n1>0,n0+" at "+mc().player.position()));
    tp(53.5,Y,6.5,0,0); step(0,()->{n0=0;n1=0;}); run(26); for(int i=0;i<110;i++) step(0,()->{ boolean w=cm()==Strides.Mode.WALL; if(w&&n1==0) n0++; n1=w?1:0; }); step(0,()->check("ceiling: climbs once, no bouncing",n0==1,n0+" at "+mc().player.position()));
    tp(0.5,Y,0.5,0,0); run(50); step(0,()->{ var e=new net.neoforged.neoforge.client.event.ComputeFovModifierEvent(mc().player,2f); NeoForge.EVENT_BUS.post(e); check("fov capped",e.getNewFovModifier()<=1.2f,mc().player.getFieldOfViewModifier()); });
    srv(3,p->p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.ELYTRA))); tp(0.5,Y,0.5,0,0); run(32); side(1,"b_elytra",80,1.9,0.5,0.6);
    srv(3,p->p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("sophisticatedbackpacks:gold_backpack"))))); tp(0.5,Y,0.5,0,0); side(1,"b_pack_stand",140,2.6,0.3,0.8); run(32); side(1,"b_pack",100,1.9,0.5,0.6);
    // 움직이는 모습
    tp(0.5,Y,30.5,0,0); step(1,()->keys(true,true)); for(int i=0;i<16;i++) step(0,()->{}); for(int i=0;i<95;i++) side(0,"clip%03d".formatted(i),115,3.0,0.5,0.7);
    // 갑옷
    srv(3,p->{ p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET)); p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE)); p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS)); p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS)); });
    tp(0.5,Y,0.5,0,0); side(1,"a_stand",40,2.6,0.3,0.8); run(32); side(1,"a_side",70,1.9,0.3,0.6); step(0,()->face(90,0)); step(2,()->{}); side(1,"skid",30,2,0.7,0.5);
    tp(0.5,Y,0.5,0,0); run(40); srv(40,p->{ check("galloping before portal",Strides.mode(p)==Strides.Mode.GALLOP,Strides.mode(p)); var n=p.server.getLevel(net.minecraft.world.level.Level.NETHER); for(int x=-3;x<=3;x++) for(int z=-3;z<=3;z++) for(int y=0;y<4;y++) n.setBlockAndUpdate(new BlockPos(x,100+y,z),y==0?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState()); keys(false,false); p.teleportTo(n,0.5,101,0.5,0,0); });
    step(40,()->keys(false,false)); srv(3,p->check("dimension change resets",p.level().dimension()==net.minecraft.world.level.Level.NETHER&&Strides.mode(p)==Strides.Mode.NONE&&p.getAttributeValue(Attributes.MOVEMENT_SPEED)<0.11&&p.getBbHeight()>1.7,Strides.mode(p)+" "+p.getAttributeValue(Attributes.MOVEMENT_SPEED)));
    srv(40,p->p.teleportTo(p.server.overworld(),0.5,Y,0.5,0,0)); step(20,()->{});
    srv(5,p->{ var s=InventoryImplants.get(p,Retro.MANTID_STRIDERS.category.index); clear(p); }); step(10,()->{keys(true,true);}); step(30,()->{}); step(0,()->check("without implant nothing happens",cm()==Strides.Mode.NONE,cm())); step(5,()->keys(false,false)); side(1,"none",40,2.6,0.3,0.8); step(5,()->{});
  }
}
