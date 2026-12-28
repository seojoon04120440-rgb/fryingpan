package rctest;
import static rctest.T.*; import static rctest.Stride.*; import static rctest.Tails.*;
import com.chromeware.body.*; import com.chromeware.cyberware.*; import kr.retrochrome.*; import kr.retrochrome.jaw.*; import kr.retrochrome.strider.*; import kr.retrochrome.tail.Tail; import kr.retrochrome.client.jaw.*;
import net.minecraft.core.*; import net.minecraft.core.component.DataComponents; import net.minecraft.core.registries.*; import net.minecraft.network.chat.Component; import net.minecraft.server.level.*; import net.minecraft.world.entity.*; import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.*; import net.minecraft.world.level.block.*; import net.neoforged.neoforge.common.NeoForge; import net.neoforged.neoforge.network.PacketDistributor;
class Jaws {
  static long t; static int food0; static double hp;
  static void bag(ServerPlayer p,int food,ItemStack... s){ p.getInventory().clearContent(); p.getFoodData().setFoodLevel(food); p.getFoodData().setSaturation(0); for(var i:s) p.getInventory().add(i); }
  static int n(ServerPlayer p,Item i){ return p.getInventory().countItem(i); }
  /** 턱이 움직이기 시작한 뒤 d틱에 찍기 */
  static void look(int action,Object... sh){ for(int i=0;i<34;i++) step(0,()->{ var l=Jaw.look(mc().player); long d=mc().level.getGameTime()-l.time(); if(l.action()==action) for(int k=0;k<sh.length;k+=3) if(d==(int)sh[k+1]){ want=(String)sh[k]; cam=(double[])sh[k+2]; } }); }
  static double[] c(double a,double d,double u,double m){ return new double[]{a,d,u,m}; }
  static void ui(java.util.function.Consumer<Object> f){ try{ f.accept(Paint.field(mc().screen,"customize")); }catch(Exception e){ check("ui",false,e); } }
  static Object call(Object o,String n,Class<?>[] t,Object... a){ try{ var m=o.getClass().getDeclaredMethod(n,t); m.setAccessible(true); return m.invoke(o,a); }catch(Exception e){ check("call "+n,false,e+" "+e.getCause()); return null; } }
  static void plan(){ Class<?> D=double.class;
    NeoForge.EVENT_BUS.addListener(Stride::pre); NeoForge.EVENT_BUS.addListener(Stride::post); step(20,()->{mc().setScreen(null);Paint.smiley();});
    srv(40,p->{ var l=p.serverLevel(); l.setDayTime(3000); for(int x=-6;x<=6;x++) for(int k=-10;k<=60;k++) l.setBlock(new BlockPos(x,Y-1,k),Blocks.STONE.defaultBlockState(),2); clear(p); put(p,it(Retro.HOLO_MANDIBLES)); p.getInventory().clearContent(); p.teleportTo(l,0.5,Y,0.5,0,0); p.setData(PlayerData.IMPLANT_COLORS,Paint.arms()); CyberLimbs.install(p,BodyPart.LEFT_ARM); CyberLimbs.install(p,BodyPart.RIGHT_ARM); });
    srv(5,p->{ check("jaw installed",Retro.HOLO_MANDIBLES.active(p)&&Retro.HOLO_MANDIBLES.active(mc().player),""); var o=p.server.getRecipeManager().byKey(RetroChrome.id("holo_mandibles")); check("mechanical recipe",o.isPresent()&&BuiltInRegistries.RECIPE_TYPE.getKey(o.get().value().getType()).toString().equals("create:mechanical_crafting"),""); });
    side(12,"j_idle",20,1.3,0.1,1.6); side(2,"j_side",80,1.3,0.1,1.6);
    // 먹지 말아야 할 것만 있을 때
    var named=new ItemStack(Items.BREAD); named.set(DataComponents.CUSTOM_NAME,Component.literal("save"));
    srv(2,p->bag(p,4,new ItemStack(Items.BEEF,3),new ItemStack(Items.ROTTEN_FLESH,3),new ItemStack(Items.CHICKEN),new ItemStack(Items.COD),new ItemStack(Items.SPIDER_EYE),new ItemStack(Items.GOLDEN_APPLE),new ItemStack(Items.CHORUS_FRUIT),new ItemStack(Items.PUFFERFISH),new ItemStack(Items.POISONOUS_POTATO),named));
    step(60,()->{}); srv(1,p->{ check("refuses raw, spoiled, golden, named food",p.getFoodData().getFoodLevel()==4&&n(p,Items.BEEF)==3&&n(p,Items.ROTTEN_FLESH)==3&&n(p,Items.GOLDEN_APPLE)==1&&n(p,Items.BREAD)==1,p.getFoodData().getFoodLevel()); check("hungry hologram",Jaw.look(p).mood()==Hologram.HUNGRY,Jaw.look(p)); }); side(1,"j_hungry",15,1.2,0.1,1.6);
    srv(1,p->bag(p,11,new ItemStack(Items.COOKED_BEEF,3),new ItemStack(Items.BEEF,2))); look(Jaw.EAT,"e_open",3,c(20,1.3,0.1,1.6),"e_grab",5,c(75,1.3,0.1,1.6),"e_bite",8,c(20,1.3,0.1,1.6));
    srv(1,p->check("eats cooked beef by itself",p.getFoodData().getFoodLevel()==19&&n(p,Items.COOKED_BEEF)==2&&n(p,Items.BEEF)==2&&!p.isUsingItem(),p.getFoodData().getFoodLevel()+" left "+n(p,Items.COOKED_BEEF)));
    step(50,()->{}); srv(1,p->check("does not waste food",n(p,Items.COOKED_BEEF)==2,n(p,Items.COOKED_BEEF)));
    srv(1,p->bag(p,12,new ItemStack(Items.MUSHROOM_STEW))); look(Jaw.EAT,"e_first",5,null); srv(1,p->check("stew returns the bowl",n(p,Items.BOWL)==1&&n(p,Items.MUSHROOM_STEW)==0&&p.getFoodData().getFoodLevel()==18,p.getFoodData().getFoodLevel()));
    // 질주하면서 먹기
    srv(1,p->{ put(p,it(Retro.MANTID_STRIDERS)); put(p,it(Retro.SCORPION_TAIL)); bag(p,20); }); tp(0.5,Y,0.5,0,0); run(30); srv(1,p->bag(p,10,new ItemStack(Items.COOKED_BEEF,1))); step(0,()->n0=0); for(int i=0;i<24;i++){ step(0,()->{ if(cm()!=Strides.Mode.GALLOP) n0++; }); if(i==13) side(0,"g_eat",60,2.2,0.4,0.7); }
    srv(1,p->check("eats while galloping",n(p,Items.COOKED_BEEF)==0&&n0==0,n0+" "+Strides.mode(p))); step(1,()->keys(false,false));
    // 물기만
    srv(3,p->{ clear(p); put(p,it(Retro.HOLO_MANDIBLES)); bag(p,20); }); tp(0.5,Y,0.5,0,0); spawn(EntityType.HUSK,0.5,2.6); srv(1,p->{ Tails.z.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE)); hp=Tails.z.getAttributeValue(Attributes.ARMOR); }); srv(2,p->hp=Tails.z.getAttributeValue(Attributes.ARMOR));
    click(); look(Jaw.BITE,"b_open",3,c(60,2.0,0.3,1.4),"b_shut",7,c(60,2.0,0.3,1.4)); srv(0,p->{ check("bite damages",h-Tails.z.getHealth()>3,h-Tails.z.getHealth()); check("armor crushed",Tails.z.getAttributeValue(Attributes.ARMOR)<=hp*.55,hp+" -> "+Tails.z.getAttributeValue(Attributes.ARMOR)); check("no sting without tail",!Tails.z.hasEffect(Tail.VENOM),""); });
    step(70,()->{}); spawn(EntityType.HUSK,0.5,2.6); step(1,()->{ log("before "+mc().hitResult.getType()+" gap "+Tail.gap(mc().player,Tails.z)+" at "+mc().player.position()+" screen "+mc().screen+" t "+mc().level.getGameTime()+" last "+Jaw.look(mc().player)); click0(); }); step(3,()->log("after "+Jaw.look(mc().player))); srv(9,p->{ log("effects "+Tails.z.getActiveEffects()+" hp "+Tails.z.getHealth()+" alive "+Tails.z.isAlive()); check("staggered",Tails.z.hasEffect(Jaw.STAGGERED)&&Tails.z.getAttributeValue(Attributes.MOVEMENT_SPEED)==0,Tails.z.getAttributeValue(Attributes.MOVEMENT_SPEED)); float q=p.getHealth(); p.invulnerableTime=0; ((Mob)Tails.z).doHurtTarget(p); check("staggered enemy cannot hit",p.getHealth()==q,p.getHealth()); h=Tails.z.getHealth(); t=Jaw.look(p).time(); });
    step(20,()->click0()); srv(6,p->check("bite cooldown",Jaw.look(p).time()==t,"")); srv(1,p->check("stagger ends",!Tails.z.hasEffect(Jaw.STAGGERED),""));
    // 꼬리 콤보
    tp(0.5,Y,0.5,0,0); step(40,()->{});
    srv(3,p->{ put(p,it(Retro.SCORPION_TAIL)); bag(p,20); }); spawn(EntityType.HUSK,0.5,2.6); step(60,()->{}); step(0,()->n1=0); click(); for(int i=0;i<24;i++) step(0,()->{ var s=st(mc().player); if(s.heavy()&&mc().level.getGameTime()-s.time()==6&&n1++==0){ want="b_combo"; cam=c(70,2.8,0.5,1.0); } });
    srv(1,p->check("bite then venom sting",Tails.z.hasEffect(Tail.VENOM)&&Tails.z.hasEffect(Jaw.CRUSHED)&&h-Tails.z.getHealth()>12,h-Tails.z.getHealth())); step(80,()->{}); click(); look(Jaw.BITE,"b_first",3,null,"b_first2",6,null);
    spawn(EntityType.VILLAGER,0.5,2.4); step(80,()->{}); srv(1,p->t=Jaw.look(p).time()); step(1,()->click0()); srv(8,p->{ check("villager is safe",Jaw.look(p).time()==t,""); Tails.z.discard(); });
    // 그림판
    srv(2,p->put(p,it(Retro.MANTID_STRIDERS))); step(3,()->net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard.b"))); step(15,()->Paint.page("holo_mandibles",0)); step(30,()->shot("p_color")); step(2,()->Paint.page("holo_mandibles",4)); step(20,()->shot("p_draw"));
    step(1,()->ui(c->{ int y=(int)call(c,"editorY",new Class[]{}); int gx=250+5,gy=y+27; call(c,"click",new Class[]{D,D,D,D},0.,0.,gx+3.5,gy+3.5); call(c,"drag",new Class[]{D,D,D,D},0.,0.,gx+3.5+7*5,gy+3.5); call(c,"release",new Class[]{D,D},gx+3.5,gy+3.5); call(c,"click",new Class[]{D,D,D,D},0.,0.,250+5+31*2+4.,y+9.); call(c,"click",new Class[]{D,D,D,D},0.,0.,250+130.,y+27+4.); }));
    step(12,()->shot("p_drawn")); srv(2,p->{ var g=p.getData(Jaw.HOLOGRAM); boolean row=true; for(int x=0;x<=5;x++) row&=g.lit(0,x,0); check("drawing reaches the server",row&&!g.lit(0,6,0),""); check("face button changes only that mood",!g.bits().subList(4,6).equals(Hologram.DEFAULT.bits().subList(4,6))&&g.bits().subList(2,4).equals(Hologram.DEFAULT.bits().subList(2,4)),""); var tag=new net.minecraft.nbt.CompoundTag(); p.saveWithoutId(tag); check("hologram in save file",tag.toString().contains("jaw_hologram"),""); });
    step(1,()->ui(c->call(c,"reset",new Class[]{int.class},1))); srv(4,p->check("reset restores hologram",p.getData(Jaw.HOLOGRAM).equals(Hologram.DEFAULT),"")); step(2,()->mc().setScreen(null));
    srv(2,p->{ p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET)); p.hurt(p.damageSources().generic(),3); }); side(8,"j_helmet",25,1.3,0.1,1.6); srv(1,p->{ check("hurt hologram",Jaw.look(p).mood()==Hologram.HURT,""); p.setItemSlot(EquipmentSlot.HEAD,ItemStack.EMPTY); p.heal(20); }); step(100,()->{});
    side(1,"f_front",20,2.4,0.3,0.9); side(2,"f_side",85,2.6,0.2,0.9); run(32); side(1,"f_run",55,2.0,0.4,0.7); step(1,()->keys(false,false)); step(5,()->{});
    // 움직이는 모습
    srv(2,p->bag(p,20)); tp(0.5,Y,0.5,0,0); srv(1,p->bag(p,11,new ItemStack(Items.COOKED_BEEF,1))); for(int i=0;i<44;i++) side(0,"clipa%03d".formatted(i),22,1.5,0.15,1.5);
    spawn(EntityType.HUSK,0.5,3.0); step(90,()->{}); for(int i=0;i<44;i++){ int k=i; step(0,()->{ if(k==5) click0(); want="clipb%03d".formatted(k); cam=c(62,3.0,0.5,1.2); }); } srv(1,p->Tails.z.discard());
  }
  static void click0(){ net.minecraft.client.KeyMapping.click(mc().options.keyAttack.getKey()); }
}
