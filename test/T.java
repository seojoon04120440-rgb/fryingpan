package rctest;
import com.chromeware.cyberware.*; import com.chromeware.sandevistan.*; import com.chromeware.surgery.*;
import java.util.*; import java.util.function.*;
import kr.retrochrome.*; import kr.retrochrome.client.RetroClient; import kr.retrochrome.mixin.SandevistanAccess;
import net.minecraft.client.*; import net.minecraft.client.gui.*; import net.minecraft.client.gui.screens.*;
import net.minecraft.core.*; import net.minecraft.core.registries.*; import net.minecraft.network.chat.Component;
import net.minecraft.resources.*; import net.minecraft.server.level.*; import net.minecraft.world.*;
import net.minecraft.world.effect.*; import net.minecraft.world.entity.*; import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.*; import net.minecraft.world.entity.animal.*; import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*; import net.minecraft.world.level.*; import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.*; import net.minecraft.world.level.levelgen.presets.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.common.Mod; import net.neoforged.neoforge.common.NeoForge; import net.neoforged.neoforge.client.event.ClientTickEvent;
@Mod("rctest") public class T {
  static int stage=0, wait=40, ok=0, bad=0; static boolean started; static final List<Runnable> S=new ArrayList<>(); static final List<Integer> W=new ArrayList<>();
  static Minecraft mc(){return Minecraft.getInstance();}
  static ServerPlayer sp(){return mc().getSingleplayerServer().getPlayerList().getPlayers().get(0);}
  static void log(String s){System.out.println("[RCT] "+s);}
  static void check(String n, boolean v, Object info){ if(v)ok++;else bad++; log((v?"PASS ":"FAIL ")+n+"  ("+info+")"); }
  static void step(int after, Runnable r){S.add(r);W.add(after);}
  static void srv(int after, Consumer<ServerPlayer> r){ step(after, ()->mc().getSingleplayerServer().submit(()->{try{r.accept(sp());}catch(Throwable t){bad++;log("FAIL exception "+t);t.printStackTrace();}}).join()); }
  static ItemStack it(Retro r){return RetroChrome.IMPLANTS.get(r).toStack();}
  static void clear(ServerPlayer p){ for(ImplantCategory c:ImplantCategory.values()) if(c!=ImplantCategory.OPERATING_SYSTEM) InventoryImplants.set(p,c.index,CyberwareSlots.EMPTY); p.getInventory().clearContent(); p.setHealth(20); p.removeAllEffects(); p.clearFire(); }
  static void put(ServerPlayer p, ItemStack s){ p.setItemInHand(InteractionHand.MAIN_HAND, s); Installing.installHeld(p); }
  static float hp; static double v0; static Zombie z; static IronGolem g; static Vec3 pos; static int air0; static BlockPos surg;
  static void shot(String n){ net.minecraft.client.Screenshot.grab(mc().gameDirectory, n+".png", mc().getMainRenderTarget(), c->{}); }
  public T(){ if(net.neoforged.fml.loading.FMLEnvironment.dist.isClient()){ if("stride".equals(System.getenv("RCPLAN"))) Stride.plan(); else if("arm".equals(System.getenv("RCPLAN"))) Stride.arm(); else if("paint".equals(System.getenv("RCPLAN"))) Paint.plan(); else if("jaw".equals(System.getenv("RCPLAN"))) Jaws.plan(); else if("tail".equals(System.getenv("RCPLAN"))) Tails.plan(); else if("gun".equals(System.getenv("RCPLAN"))) Guns.plan(); else if("gunfp".equals(System.getenv("RCPLAN"))) Guns.first(); else if("look".equals(System.getenv("RCPLAN"))) Guns.look(); else if("nano".equals(System.getenv("RCPLAN"))) Nanos.plan(); else if("nanoclip".equals(System.getenv("RCPLAN"))) Nanos.clip(); else if("nanopose".equals(System.getenv("RCPLAN"))) Nanos.pose(); else if("nanolook".equals(System.getenv("RCPLAN"))) Nanos.look(); else if("noxads".equals(System.getenv("RCPLAN"))) Noxes.ads(); else if("noxclip".equals(System.getenv("RCPLAN"))) Noxes.clip(); else if("nox".equals(System.getenv("RCPLAN"))) Noxes.plan(); else if("bench".equals(System.getenv("RCPLAN"))) Bench.plan(); else if("mphost".equals(System.getenv("RCPLAN"))) Mp.host(); else if(Mp.GUEST) Mp.guest(); else if("notacz".equals(System.getenv("RCPLAN"))) NoTacz.plan(); else plan(); NeoForge.EVENT_BUS.addListener(T::tick);} }
  static void tick(ClientTickEvent.Post e){
    if(wait-->0) return;
    if(!started){ if(!(mc().screen instanceof TitleScreen)){ if(mc().screen!=null) log("screen "+mc().screen.getClass().getSimpleName()); wait=20; if(mc().screen!=null && !(mc().screen instanceof TitleScreen)) mc().setScreen(new TitleScreen()); return;} started=true; if(Mp.GUEST){ Mp.join(); wait=40; return; }
      GameRules gr=new GameRules(); gr.getRule(GameRules.RULE_DOMOBSPAWNING).set(false,null); gr.getRule(GameRules.RULE_NATURAL_REGENERATION).set(false,null); gr.getRule(GameRules.RULE_DAYLIGHT).set(false,null);
      mc().createWorldOpenFlows().createFreshLevel("rct"+System.currentTimeMillis(), new LevelSettings("rct",GameType.SURVIVAL,false,Difficulty.NORMAL,true,gr,WorldDataConfiguration.DEFAULT), new WorldOptions(1,false,false), a->a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), null);
      wait=60; return; }
    if(Mp.GUEST&&mc().player==null&&mc().screen instanceof net.minecraft.client.gui.screens.DisconnectedScreen&&stage<S.size()){ Mp.join(); wait=60; return; }
    if(Mp.GUEST?mc().player==null:mc().player==null||mc().getSingleplayerServer()==null||mc().getSingleplayerServer().getPlayerList().getPlayers().isEmpty()){wait=10;return;}
    if(stage>=S.size()){ log("DONE pass="+ok+" fail="+bad); Runtime.getRuntime().halt(0);} 
    int i=stage++; try{S.get(i).run();}catch(Throwable t){bad++;log("FAIL step "+i+" "+t);t.printStackTrace();} wait=W.get(i);
  }
  static void plan(){
    step(20,()->mc().setScreen(null));
    srv(5,p->{ var rm=p.server.getRecipeManager(); for(Retro r:Retro.values()){ var h=rm.byKey(RetroChrome.id(r.id)); check("recipe "+r.id,h.isPresent()&&h.get().value().getResultItem(p.registryAccess()).is(RetroChrome.IMPLANTS.get(r).get())&&h.get().value().getIngredients().stream().noneMatch(x->!x.isEmpty()&&Arrays.stream(x.getItems()).anyMatch(s->s.is(Items.BARRIER))),h.isPresent());
        ItemStack s=it(r); check("surgery accepts "+r.id, Surgery.installable(s)&&Sockets.fitting(s).size()==r.category.sockets(), Sockets.fitting(s).size()); }
      clear(p); for(Retro r:Retro.values()) put(p,it(r));
      for(Retro r:Retro.values()) check("installed "+r.id, r.active(p), r.category);
      check("capacity used", CyberwareCapacity.used(p)==216, CyberwareCapacity.used(p)+"/"+CyberwareCapacity.limit(p));
      check("sandevistan duration 160->200", SandevistanImplant.duration(p)==200, SandevistanImplant.duration(p));
      check("hunger 0.7", Math.abs(ImplantEffects.allExhaustion(p,1f)-0.7f)<1e-4, ImplantEffects.allExhaustion(p,1f));
      p.setHealth(8); p.addEffect(new MobEffectInstance(MobEffects.POISON,200,0)); });
    step(1,()->{});
    srv(80,p->hp=p.getHealth());
    srv(2,p->{check("poison heals",p.getHealth()>hp+2,hp+" -> "+p.getHealth()); p.removeAllEffects(); p.setHealth(15); hp=15; p.setRemainingFireTicks(200);});
    srv(60,p->{ g=EntityType.IRON_GOLEM.create(p.serverLevel()); g.setNoAi(true); g.moveTo(p.getX()+4,p.getY(),p.getZ()); p.serverLevel().addFreshEntity(g); });
    srv(25,p->{ check("burning does not hurt",p.getHealth()==15&&p.isOnFire(),p.getHealth()+" fire="+p.isOnFire()); float a=g.getHealth(); g.hurt(p.damageSources().playerAttack(p),5); v0=a-g.getHealth(); p.clearFire(); });
    srv(25,p->{ g.invulnerableTime=0; float a=g.getHealth(); g.hurt(p.damageSources().playerAttack(p),5); double n=a-g.getHealth(); check("burning damage x1.2",Math.abs(v0/n-1.2)<0.02,n+" -> "+v0); g.discard();
      p.hurt(p.damageSources().lava(),2); check("lava still hurts",p.getHealth()<15,p.getHealth()); p.invulnerableTime=0; p.clearFire(); p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE)); });
    srv(3,p->{ v0=p.getAttributeValue(Attributes.ARMOR); p.setHealth(15); p.invulnerableTime=0; p.hurt(p.damageSources().lightningBolt(),5); check("lightning absorbed",p.getHealth()==15,p.getHealth()); });
    srv(210,p->check("armor +50%",p.getAttributeValue(Attributes.ARMOR)>v0*1.4,v0+" -> "+p.getAttributeValue(Attributes.ARMOR)));
    srv(2,p->{ check("armor back",p.getAttributeValue(Attributes.ARMOR)==v0,p.getAttributeValue(Attributes.ARMOR)); BlockPos b=p.blockPosition(); for(int y=0;y<4;y++) for(int x=-1;x<=1;x++) for(int k=-1;k<=1;k++) p.level().setBlockAndUpdate(b.offset(x,y,k),(x==0&&k==0)?Blocks.WATER.defaultBlockState():Blocks.GLASS.defaultBlockState()); p.setAirSupply(300); });
    srv(60,p->air0=p.getAirSupply());
    srv(2,p->{ int d=air0-p.getAirSupply(); check("breath x3",d>=17&&d<=23,"60 ticks used "+d); BlockPos b=p.blockPosition(); for(int y=0;y<5;y++) for(int x=-2;x<=2;x++) for(int k=-2;k<=2;k++) p.level().setBlockAndUpdate(b.offset(x,y,k),Blocks.AIR.defaultBlockState()); p.setHealth(20); p.serverLevel().setDayTime(18000);});
    srv(1,p->{ z=EntityType.ZOMBIE.create(p.serverLevel()); z.moveTo(p.getX()+12,p.getY(),p.getZ()); p.serverLevel().addFreshEntity(z); z.setTarget(p); TimeField f=SandevistanAccess.retrochrome$fields().get(p.getUUID()); check("accelerator starts when targeted",f!=null&&f.slowdown()==50&&f.ownerImmune(),f); });
    srv(40,p->{});
    step(1,()->shot("accelerator"));
    srv(40,p->check("accelerator still on at 2s",Sandevistan.running(p,2)&&Sandevistan.slowdown(z)==50,Sandevistan.slowdown(z)));
    srv(2,p->{ check("accelerator ended after 3s",!SandevistanAccess.retrochrome$fields().containsKey(p.getUUID()),""); check("accelerator cooldown",ImplantEffects.state(p).clock(SynapticAccelerator.COOLDOWN)>600,ImplantEffects.state(p).clock(SynapticAccelerator.COOLDOWN)); z.setTarget(null); z.setTarget(p); check("no restart on cooldown",!Sandevistan.running(p,2),""); z.discard(); });
    srv(4,p->{ InventoryImplants.set(p,Retro.NANO_CORE.category.index,CyberwareSlots.EMPTY); put(p,it(Retro.METABOLIC_EDITOR)); put(p,it(Retro.SYN_LUNGS)); check("nano core out for the air dodge",!Retro.NANO_CORE.active(p)&&Retro.SYN_LUNGS.active(p),""); });
    srv(6,p->p.teleportTo(p.getX(),p.getY()+12,p.getZ()));
    step(3,()->{ pos=mc().player.position(); check("air dodge fires",RetroClient.dodge(mc().player),mc().player.onGround()); check("only once per jump",!RetroClient.dodge(mc().player),""); });
    srv(9,p->{ p.setHealth(20); p.invulnerableTime=0; Zombie q=EntityType.ZOMBIE.create(p.serverLevel()); q.moveTo(p.position()); p.hurt(p.damageSources().mobAttack(q),4); check("dodge avoids attack",p.getHealth()==20,p.getHealth()); });
    srv(40,p->{ double d=Math.hypot(p.getX()-pos.x,p.getZ()-pos.z); check("dodge distance (server)",d>3&&d<14,d); p.invulnerableTime=0; Zombie q=EntityType.ZOMBIE.create(p.serverLevel()); q.moveTo(p.position()); p.hurt(p.damageSources().mobAttack(q),4); check("attack lands afterwards",p.getHealth()<20,p.getHealth()); });
    // 케렌지코프: 기본값과 비교
    srv(5,p->{ clear(p); put(p,Implant.KERENZIKOV.stack()); p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BOW)); p.getInventory().add(new ItemStack(Items.ARROW,64)); check("removed cleanly",!Retro.NANORELAYS.active(p)&&SandevistanImplant.duration(p)==160,SandevistanImplant.duration(p)); });
    step(12,()->mc().options.keyUse.setDown(true));
    srv(2,p->{ log("cd="+ImplantEffects.state(p).clock("kerenzikov_cooldown")+" active="+Kerenzikov.active(p)); TimeField f=SandevistanAccess.retrochrome$fields().get(p.getUUID()); check("kerenzikov base 60%",f!=null&&f.slowdown()==60,f==null?"none using="+p.isUsingItem():f.slowdown()+" left="+(SandevistanAccess.retrochrome$ends().get(p.getUUID())-Sandevistan.serverTicks())); });
    step(5,()->mc().options.keyUse.setDown(false));
    srv(5,p->{ p.stopUsingItem(); put(p,it(Retro.NANORELAYS)); put(p,it(Retro.KERENZIKOV_BOOST_SYSTEM)); p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BOW)); ImplantEffects.clock(p,"kerenzikov_cooldown",0); });
    step(4,()->mc().options.keyUse.setDown(true));
    srv(20,p->{ TimeField f=SandevistanAccess.retrochrome$fields().get(p.getUUID()); long left=f==null?0:SandevistanAccess.retrochrome$ends().get(p.getUUID())-Sandevistan.serverTicks(); check("kerenzikov boosted 75%",f!=null&&f.slowdown()==75,f==null?"none":f.slowdown()); check("kerenzikov 94 ticks",left>=84&&left<=94,left); });
    step(5,()->mc().options.keyUse.setDown(false));
    srv(10,p->{ p.serverLevel().setDayTime(6000); clear(p); BlockPos o=p.blockPosition().offset(4,0,0); surg=o; var l=p.serverLevel(); for(BlockPos q:BlockPos.betweenClosed(o.offset(-4,0,-4),o.offset(4,3,4))) l.setBlockAndUpdate(q,Blocks.AIR.defaultBlockState());
      p.setYRot(0); p.setXRot(90); ItemStack ch=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("chromeware:surgery_chair"))); p.setItemInHand(InteractionHand.MAIN_HAND,ch);
      var hit=new net.minecraft.world.phys.BlockHitResult(Vec3.atBottomCenterOf(o),Direction.UP,o.below(),false); log("chair "+ch.useOn(new net.minecraft.world.item.context.UseOnContext(p,InteractionHand.MAIN_HAND,hit))+" "+l.getBlockState(o));
      var cs=p.server.createCommandSourceStack().withLevel(l); BlockPos A=o.offset(2,0,0),D=o.offset(2,0,2),C=o.offset(3,0,0);
      for(String c:new String[]{"setblock %d %d %d create:creative_motor[facing=up]{ScrollValue:128}".formatted(C.getX(),C.getY()-1,C.getZ()),"setblock %d %d %d create:cogwheel[axis=y]".formatted(C.getX(),C.getY(),C.getZ()),"setblock %d %d %d create:depot".formatted(D.getX(),D.getY(),D.getZ()),
       "setblock %d %d %d create:mechanical_arm{InteractionPoints:[{Type:\"create:depot\",Pos:[I;0,0,2],Mode:\"TAKE\"},{Type:\"chromeware:surgery_chair\",Pos:[I;-2,0,0],Mode:\"DEPOSIT\"}]}".formatted(A.getX(),A.getY(),A.getZ())}) p.server.getCommands().performPrefixedCommand(cs,c);
      });
    srv(30,p->{ var l=p.serverLevel(); BlockPos D=surg.offset(2,0,2); var h=l.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,D,Direction.UP); log("depot left "+h.insertItem(0,it(Retro.SYNAPTIC_ACCELERATOR),false)); log("arm "+l.getBlockState(surg.offset(2,0,0))+" speed "+((com.simibubi.create.content.kinetics.base.KineticBlockEntity)l.getBlockEntity(surg.offset(2,0,0))).getSpeed());
      try{ var m=Surgery.class.getDeclaredMethod("sit",Level.class,BlockPos.class,LivingEntity.class); m.setAccessible(true); log("sit "+m.invoke(null,l,surg,p)); }catch(Exception x){throw new RuntimeException(x);} });
    srv(60,p->Surgery.operate(p,it(Retro.SYNAPTIC_ACCELERATOR),"nervous_system",1));
    step(20,()->mc().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
    step(1,()->shot("surgery1")); step(60,()->{}); step(1,()->shot("surgery2")); step(60,()->{}); step(200,()->shot("surgery3"));
    srv(5,p->{ check("real surgery with mechanical arm",Retro.SYNAPTIC_ACCELERATOR.active(p)&&InventoryImplants.get(p,3).get(1).installed(),InventoryImplants.get(p,3)); p.stopRiding(); });
    step(5,()->mc().options.setCameraType(CameraType.FIRST_PERSON));
    srv(5,p->{ p.stopUsingItem(); clear(p); for(Retro r:Retro.values()) put(p,it(r)); p.getInventory().clearContent(); });
    srv(1,p->p.serverLevel().setDayTime(6000)); step(20,()->com.chromeware.client.cyberware.CyberwareMenuClient.class.getName());
    step(30,()->{ try{ for(var k:net.minecraft.client.KeyMapping.class.getDeclaredFields()){} net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard.b")); }catch(Throwable t){log("menu "+t);} });
    step(5,()->{ log("menu screen "+(mc().screen==null?"none":mc().screen.getClass().getName())); shot("menu"); });
    step(12,()->{ if(mc().screen instanceof com.chromeware.client.cyberware.CyberwareScreen c){ log("widgets "+c.children().size()); } mc().setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc().player)); mc().setScreen(null);}); step(20,()->mc().setScreen(new Tips(0)));
    step(5,()->shot("tips0"));
    step(20,()->mc().setScreen(new Tips(4)));
    step(5,()->shot("tips1")); step(20,()->mc().setScreen(new Tips(5))); step(5,()->shot("tips2"));
    step(20,()->{ mc().setScreen(null); mc().player.getInventory(); });
  }
  static class Tips extends Screen { final int from; Tips(int f){super(Component.empty());from=f;}
    public void render(GuiGraphics g2,int mx,int my,float pt){ g2.fill(0,0,width,height,0xFF8B8B8B); for(int i=0;i<4;i++){ ItemStack s=it(Retro.values()[from+i]); int x=(i%2)*(width/2)+4,y=(i/2)*(height/2)+4; g2.pose().pushPose(); g2.pose().translate(x,y,0); g2.pose().scale(2,2,1); g2.renderItem(s,0,0); g2.pose().popPose(); g2.renderComponentTooltip(font,Screen.getTooltipFromItem(minecraft,s),x+30,y+16);} }
    public boolean isPauseScreen(){return false;} }
}
