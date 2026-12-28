package rctest;
import static rctest.T.*; import static rctest.Stride.*;
import com.chromeware.body.*; import com.chromeware.cyberware.*; import java.util.*; import kr.retrochrome.*; import kr.retrochrome.client.strider.*; import kr.retrochrome.client.tail.*;
import com.mojang.blaze3d.platform.NativeImage; import net.minecraft.client.renderer.texture.DynamicTexture; import net.minecraft.core.*; import net.minecraft.server.level.*;
import net.minecraft.world.level.block.*; import net.neoforged.neoforge.common.NeoForge; import net.neoforged.neoforge.network.PacketDistributor;
class Paint {
  static void smiley(){ var img=new NativeImage(64,64,true); for(int x=0;x<64;x++) for(int y=0;y<64;y++) img.setPixelRGBA(x,y,(y<16&&x>=32||y>=32&&y<48||y>=48&&(x<16||x>=48))?0:0xFFA2A2A2);
    int k=0xFF000000; int[][] f={{10,11},{13,11},{10,13},{13,13},{10,14},{11,14},{12,14},{13,14}}; for(int[] q:f) img.setPixelRGBA(q[0],q[1],k);
    mc().getTextureManager().register(mc().player.getSkin().texture(),new DynamicTexture(img)); }
  static Object field(Object o,String n)throws Exception{ var f=o.getClass().getDeclaredField(n); f.setAccessible(true); return f.get(o); }
  static void page(String implant,int part){ try{ var s=mc().screen; var pf=s.getClass().getDeclaredField("page"); pf.setAccessible(true); for(Object e:pf.getType().getEnumConstants()) if(e.toString().startsWith("CUSTOM")) pf.set(s,e); var c=field(s,"customize"); var i=c.getClass().getDeclaredMethod("init"); i.setAccessible(true); i.invoke(c); var m=c.getClass().getDeclaredMethod("show",String.class); m.setAccessible(true); m.invoke(c,implant); var sp=c.getClass().getDeclaredField("selectedPart"); sp.setAccessible(true); sp.set(c,part); var r=c.getClass().getDeclaredMethod("rows"); r.setAccessible(true); log("rows "+r.invoke(c)); }catch(Exception e){ check("open page "+implant,false,e+" "+e.getCause()); } }
  static ImplantColors arms(){ var m=new HashMap<String,Integer>(); int w=0xFFFFF0,k=0x050505;
    for(String a:new String[]{"cyber_left_arm","cyber_right_arm"}){ for(String q:"shoulder forearm wrist hand knuckles inner_plate guard".split(" ")) m.put(a+":"+q,w); for(String q:"upper_arm shoulder_socket elbow_link elbow elbow_axle".split(" ")) m.put(a+":"+q,k); }
    m.put("mantis_blades:blades",w); for(String q:"blade_spines blade_hinge struts sliders wrist_pivot housing blade_bay mounts top_plates bottom_plates plate_pistons plate_rods".split(" ")) m.put("mantis_blades:"+q,k); return new ImplantColors(m); }
  static void set(String k,int v){ PacketDistributor.sendToServer(new ImplantPackets.SetColor(k,v)); }
  static void shots(String n){ side(8,n+"_front",20,2.3,0.3,0.7); side(2,n+"_side",90,2.6,0.2,0.8); side(2,n+"_back",150,2.6,0.4,0.8); run(32); side(1,n+"_run",80,2.2,0.3,0.6); side(1,n+"_run2",30,2.2,0.6,0.6); step(1,()->keys(false,false)); tp(0.5,Y,0.5,0,0); }
  static void plan(){
    NeoForge.EVENT_BUS.addListener(Stride::pre); NeoForge.EVENT_BUS.addListener(Stride::post); step(20,()->{mc().setScreen(null);smiley();});
    srv(40,p->{ var l=p.serverLevel(); l.setDayTime(3000); for(int x=-6;x<=6;x++) for(int k=-10;k<=50;k++) l.setBlock(new BlockPos(x,Y-1,k),Blocks.STONE.defaultBlockState(),2); clear(p); put(p,it(Retro.MANTID_STRIDERS)); put(p,it(Retro.SCORPION_TAIL)); p.teleportTo(l,0.5,Y,0.5,0,0); });
    for(int i=0;i<2;i++) srv(2,p->{ put(p,CyberwareItems.MANTIS_BLADES.toStack()); }); srv(2,p->{ CyberLimbs.install(p,BodyPart.LEFT_ARM); CyberLimbs.install(p,BodyPart.RIGHT_ARM); p.getInventory().clearContent(); });
    shots("o"); srv(3,p->{ p.setData(PlayerData.IMPLANT_COLORS,arms()); com.chromeware.mantis.MantisImplant.toggle(p); }); shots("w");
    step(1,()->{ set("mantid_striders:lights",0xF2851F); set("scorpion_tail:lights",0xF2851F); set("mantid_striders:nonsense",1); set("scorpion_tail:shells",0xE03131); });
    srv(5,p->{ var c=p.getData(PlayerData.IMPLANT_COLORS); check("colors saved",Objects.equals(c.get("mantid_striders","lights"),0xF2851F)&&Objects.equals(c.get("scorpion_tail","shells"),0xE03131)&&c.get("mantid_striders","nonsense")==null,c.colors().size()); check("client sees colors",Objects.equals(mc().player.getData(PlayerData.IMPLANT_COLORS).get("scorpion_tail","shells"),0xE03131),""); var t=new net.minecraft.nbt.CompoundTag(); p.saveWithoutId(t); check("colors in save file",t.toString().contains("scorpion_tail:shells"),""); });
    side(5,"c_back",140,2.6,0.4,0.8); step(1,()->set("scorpion_tail:shells",-1));
    step(20,()->net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard.b"))); step(15,()->page("mantid_striders",0)); step(25,()->shot("page_legs")); step(3,()->page("scorpion_tail",4)); step(25,()->shot("page_tail"));
    step(3,()->{ mc().setScreen(null); PacketDistributor.sendToServer(new ImplantPackets.SetDisplay("scorpion_tail",1)); PacketDistributor.sendToServer(new ImplantPackets.SetDisplay("mantid_striders",1)); });
    step(8,()->check("models can be hidden",!TailAnim.wears(mc().player)&&!StrideAnim.wears(mc().player),"")); shots("h");
  }
}
