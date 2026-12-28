package rctest;
import static rctest.T.*;
import kr.retrochrome.*; import kr.retrochrome.shotgun.Shotgun; import net.minecraft.world.entity.HumanoidArm;
class NoTacz {
  static void plan(){
    step(20,()->mc().setScreen(null));
    srv(5,p->{ clear(p); check("tacz is absent",!Shotgun.available(),""); check("no recipe",p.server.getRecipeManager().byKey(RetroChrome.id("arm_shotgun")).isEmpty(),""); check("others keep recipes",p.server.getRecipeManager().byKey(RetroChrome.id("mantid_striders")).isPresent(),"");
      for(var r:Retro.values()) put(p,it(r)); check("others work",Retro.SCORPION_TAIL.active(p)&&Retro.HOLO_MANDIBLES.active(p),""); com.chromeware.cyberware.ArmControls.toggle(p); });
    step(20,()->check("shotgun stays folded",!Shotgun.out(mc().player),""));
    step(5,()->net.minecraft.client.KeyMapping.click(mc().options.keyAttack.getKey()));
  }
}
