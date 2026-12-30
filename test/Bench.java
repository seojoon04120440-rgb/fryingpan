package rctest;
import static rctest.T.*;
import com.mojang.blaze3d.vertex.*; import kr.retrochrome.*; import kr.retrochrome.nano.*; import kr.retrochrome.client.*;
import net.minecraft.client.player.*; import net.minecraft.client.renderer.*; import net.minecraft.client.renderer.entity.player.*; import net.minecraft.client.renderer.entity.layers.*; import net.minecraft.client.renderer.entity.*; import net.minecraft.client.model.*;
import net.minecraft.world.entity.*; import com.chromeware.cyberware.*; import java.util.*;
class Bench {
  static int verts;
  static final VertexConsumer NONE=new VertexConsumer(){ public VertexConsumer addVertex(float x,float y,float z){verts++;return this;} public VertexConsumer setColor(int r,int g,int b,int a){return this;} public VertexConsumer setUv(float u,float v){return this;} public VertexConsumer setUv1(int u,int v){return this;} public VertexConsumer setUv2(int u,int v){return this;} public VertexConsumer setNormal(float x,float y,float z){return this;} };
  @SuppressWarnings({"unchecked","rawtypes"}) static void plan(){
    step(20,()->mc().setScreen(null)); srv(30,p->{ clear(p); for(var r:new Retro[]{Retro.MANTID_STRIDERS,Retro.SCORPION_TAIL,Retro.HOLO_MANDIBLES,Retro.NANO_CORE,Retro.ARM_SHOTGUN}) put(p,it(r)); ArmControls.toggle(p); });
    step(40,()->{ var pl=mc().player; var r=(PlayerRenderer)(EntityRenderer)mc().getEntityRenderDispatcher().getRenderer(pl);
      try{ var f=LivingEntityRenderer.class.getDeclaredField("layers"); f.setAccessible(true); List<RenderLayer> ls=(List<RenderLayer>)f.get(r); MultiBufferSource none=t->NONE; PoseStack ps=new PoseStack();
        for(int warm=0;warm<2;warm++){ double all=0; for(RenderLayer l:ls){ if(!l.getClass().getName().startsWith("kr.retrochrome")) continue; int n=4000; verts=0; long t=System.nanoTime(); for(int i=0;i<n;i++) l.render(ps,none,15728880,pl,0f,0f,.5f,pl.tickCount+.5f,0f,0f); double us=(System.nanoTime()-t)/1000.0/n; all+=us; if(warm==1) log(String.format("layer %-16s %.1f us, %d vertices",l.getClass().getSimpleName(),us,verts/n)); } if(warm==1) log(String.format("layers total %.1f us per player per frame",all)); }
        int n=20000; for(int k=0;k<2;k++){ long t=System.nanoTime(); for(int i=0;i<n;i++) Retro.NANO_CORE.active(pl); double a=(System.nanoTime()-t)/(double)n; t=System.nanoTime(); for(int i=0;i<n;i++) ImplantPaint.colors(pl,Retro.NANO_CORE); double b=(System.nanoTime()-t)/(double)n; t=System.nanoTime(); for(int i=0;i<n;i++) Nano.out(pl); double c=(System.nanoTime()-t)/(double)n; if(k==1) log(String.format("active %.0f ns, colors %.0f ns, nano out %.0f ns",a,b,c)); }
      }catch(Exception e){ log("FAIL "+e); e.printStackTrace(); } });
  }
}
