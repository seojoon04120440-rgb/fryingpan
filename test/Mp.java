package rctest;
import static rctest.T.*; import static rctest.Stride.*;
import com.chromeware.cyberware.*; import kr.retrochrome.*; import kr.retrochrome.nano.*; import kr.retrochrome.nox.*; import kr.retrochrome.shotgun.*; import kr.retrochrome.strider.*;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import net.minecraft.client.KeyMapping; import net.minecraft.client.gui.screens.*; import net.minecraft.client.multiplayer.*; import net.minecraft.client.multiplayer.resolver.*;
import net.minecraft.core.*; import net.minecraft.server.level.ServerPlayer; import net.minecraft.world.*; import net.minecraft.world.entity.*; import net.minecraft.world.entity.ai.attributes.*; import net.minecraft.world.level.*; import net.minecraft.world.level.block.*; import net.neoforged.neoforge.common.NeoForge;
import java.util.function.*;
class Mp {
  static final boolean GUEST="mpguest".equals(System.getenv("RCPLAN")); static LivingEntity z,y; static float h;
  static void join(){ ConnectScreen.startConnecting(new TitleScreen(),mc(),ServerAddress.parseString("127.0.0.1:25599"),new ServerData("t","127.0.0.1:25599",ServerData.Type.OTHER),false,null); }
  static void until(String n,BooleanSupplier c){ int[] k={0}; step(1,()->{ boolean ok=c.getAsBoolean(); if(!ok&&k[0]++<1100) stage--; else if(!ok){ bad++; log("FAIL waited for "+n); } }); }
  static ServerPlayer g(){ return mc().getSingleplayerServer().getPlayerList().getPlayers().stream().filter(p->p.getGameProfile().getName().equals("Friend")).findFirst().orElse(null); }
  static void both(int after,BiConsumer<ServerPlayer,ServerPlayer> r){ srv(after,p->r.accept(p,g())); }
  static void go(int n){ both(1,(a,b)->b.setExperienceLevels(n)); if(n<8) until("ack "+n,()->g()!=null&&g().getInventory().selected==n%9); }
  static void sees(int k){ until("signal "+k,()->mc().player!=null&&mc().player.experienceLevel>=k); step(1,()->{ if(mc().player!=null&&k!=6) mc().player.getInventory().selected=k%9; }); if(k==6) step(1,()->mc().player.getInventory().selected=6); }
  static void shots(String n,int count,int gap){ for(int i=0;i<count;i++){ int k=i; step(gap,()->{want=n+k;cam=null;}); } }
  static LivingEntity husk(ServerPlayer p,double x,double zz){ var m=mob(p,EntityType.HUSK,x,Y,zz,false); m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400); m.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); m.setHealth(400); return m; }
  static void at(ServerPlayer p,double x,double zz,float yaw){ p.teleportTo(p.serverLevel(),x,Y,zz,yaw,8); p.setHealth(20); p.invulnerableTime=0; }
  static void host(){ NeoForge.EVENT_BUS.addListener(Stride::pre); NeoForge.EVENT_BUS.addListener(Stride::post); step(20,()->mc().setScreen(null));
    srv(5,p->{ p.server.setUsesAuthentication(false); check("opened",p.server.publishServer(GameType.SURVIVAL,true,25599),p.server.getPort()); var l=p.serverLevel(); l.setDayTime(3000); for(int x=-10;x<=10;x++) for(int k=-10;k<=70;k++) l.setBlock(new BlockPos(x,Y-1,k),Blocks.STONE.defaultBlockState(),2); });
    until("friend",()->g()!=null); step(40,()->{});
    both(20,(a,b)->{ log("players "+a.server.getPlayerList().getPlayers().size()+" friend id "+b.getId()); clear(a); clear(b); put(a,it(Retro.ARM_SHOTGUN)); put(a,it(Retro.ARM_SHOTGUN)); for(var r:new Retro[]{Retro.MANTID_STRIDERS,Retro.SCORPION_TAIL,Retro.HOLO_MANDIBLES,Retro.NANO_CORE}) put(b,it(r)); a.getInventory().clearContent(); b.getInventory().clearContent(); at(a,0.5,0.5,0); at(b,0.5,4.5,180); });
    shots("h_stand",1,2);
    both(16,(a,b)->{ ArmControls.toggle(b); a.setData(Shotgun.STATE,new Shotgun.Pair(new Shotgun.Barrel(false,2,-1000,-1),new Shotgun.Barrel(false,2,-1000,-1))); ArmControls.toggle(a); }); shots("h_blades",1,2); go(1); step(30,()->{});
    // 친구가 내 옆에서 벤다
    both(10,(a,b)->{ at(a,1.6,6.0,150); at(b,0.5,4.5,0); z=husk(a,0.5,7.3); h=400; }); go(2); shots("h_slash",8,1); both(1,(a,b)->{ check("friend's slash hits the husk",z.getHealth()<h,400-z.getHealth()); check("and not me",a.getHealth()==20,a.getHealth()); });
    // 대검
    both(5,(a,b)->{ at(a,1.4,6.6,170); at(b,0.5,4.5,0); h=z.getHealth(); }); go(3); shots("h_great",40,1); both(1,(a,b)->{ check("friend's greatsword hits the husk",h-z.getHealth()>15,h-z.getHealth()); check("and not me either",a.getHealth()==20,a.getHealth()); });
    // 대시
    both(60,(a,b)->{ at(a,1.3,7.5,120); at(b,0.5,4.5,0); z.teleportTo(0.5,Y,6.6); h=z.getHealth(); }); go(4); shots("h_dash",12,0); both(4,(a,b)->{ check("friend dashed",b.getZ()>7.5,b.position()); check("dash cuts the husk, not me",z.getHealth()<h&&a.getHealth()==20,h-z.getHealth()+" me "+a.getHealth()); });
    // 질주
    both(5,(a,b)->{ z.discard(); at(a,6.5,14.5,90); at(b,0.5,0.5,0); }); go(5); step(20,()->{}); shots("h_run",14,1); both(1,(a,b)->check("friend gallops",Strides.mode(b)==Strides.Mode.GALLOP||b.getZ()>8,Strides.mode(b)+" "+b.position())); step(30,()->{});
    // 녹스
    both(10,(a,b)->{ ArmImplants.retractAll(b); at(a,2.0,9.5,150); at(b,0.5,2.5,0); b.getInventory().setItem(6,Nox.stack()); z=husk(a,0.5,9.5); y=husk(a,-1.5,10.0); }); go(6); shots("h_nox",45,1); both(20,(a,b)->{ check("friend's gun infects",Blackwall.noise(z).burst()>0||Blackwall.noise(z).amount()>0,Blackwall.noise(z)); check("spreads to the other husk",Blackwall.noise(y).amount()>0||y.getHealth()<400,Blackwall.noise(y)); check("never to me",Blackwall.noise(a).amount()==0&&a.getHealth()==20,Blackwall.noise(a)+" "+a.getHealth()); });
    // 내가 샷건을 쏘는 모습을 친구가 본다
    both(5,(a,b)->{ z.discard(); y.discard(); a.setData(Shotgun.STATE,new Shotgun.Pair(new Shotgun.Barrel(true,2,-1000,-1),new Shotgun.Barrel(true,2,-1000,-1))); at(a,0.5,0.5,60); at(b,0.5,4.5,180); }); go(7); step(14,()->KeyMapping.click(mc().options.keyAttack.getKey())); step(30,()->{});
    // 죽었다 살아나기
    both(5,(a,b)->{ b.setData(Nano.STATE,Nano.state(b)); b.kill(); }); go(8); until("friend back",()->g()!=null&&g().isAlive()); step(30,()->{}); both(2,(a,b)->{ check("clean after respawn",!Nano.state(b).out()&&Strides.mode(b)==Strides.Mode.NONE,Nano.state(b)); if(!Retro.NANO_CORE.active(b)) put(b,it(Retro.NANO_CORE)); at(b,0.5,4.5,180); ArmControls.toggle(b); }); step(20,()->{}); both(1,(a,b)->check("blades again",Nano.out(b),Nano.state(b))); shots("h_again",1,2);
    go(9); until("friend left",()->g()==null); step(20,()->log("friend left cleanly")); }
  static IClientPlayerGunOperator op(){ return IClientPlayerGunOperator.fromLocalPlayer(mc().player); }
  static void guest(){ NeoForge.EVENT_BUS.addListener(Stride::pre); NeoForge.EVENT_BUS.addListener(Stride::post); step(5,()->{ log("joined "+mc().player.getName().getString()); mc().setScreen(null); });
    sees(1); shots("g_host",1,2); step(0,()->check("I see my blades",Nano.out(mc().player),""));
    sees(2); step(3,()->{}); step(6,()->KeyMapping.click(mc().options.keyAttack.getKey()));
    sees(3); step(3,()->{}); step(26,()->{ mc().options.keyAttack.setDown(true); KeyMapping.click(mc().options.keyAttack.getKey()); }); step(1,()->mc().options.keyAttack.setDown(false));
    sees(4); step(3,()->{}); step(1,()->kr.retrochrome.client.RetroClient.dodge(mc().player));
    sees(5); step(3,()->{}); step(50,()->keys(true,true)); step(1,()->keys(false,false));
    sees(6); step(16,()->{}); for(int i=0;i<34;i++) step(1,()->{ face(0,4); op().shoot(); });
    sees(7); shots("g_fire",16,1);
    sees(8); until("dead",()->mc().player.isDeadOrDying()||mc().screen instanceof DeathScreen); step(20,()->mc().player.respawn()); step(5,()->mc().setScreen(null));
    sees(9); step(5,()->{ log("leaving"); mc().level.disconnect(); }); step(20,()->{}); }
}
