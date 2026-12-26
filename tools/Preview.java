import com.forearm_saw_gauntlet.client.render.*;
import com.forearm_saw_gauntlet.client.render.GauntletMesh.Quad;
import com.forearm_saw_gauntlet.client.render.ArmPose.Anim;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import javax.imageio.ImageIO;

/** 게임 밖에서 모양과 1인칭 자세를 확인하는 간단한 렌더러. 사용: java Preview 결과.png [icon.png] */
public class Preview {
	static final int W = 640, H = 360; static BufferedImage tex, out; static float[] depth;
	static float[] mul(float[] a, float[] b) { float[] r = new float[12]; for (int i=0;i<3;i++) for (int j=0;j<4;j++) r[i*4+j]=a[i*4]*b[j]+a[i*4+1]*b[4+j]+a[i*4+2]*b[8+j]+(j==3?a[i*4+3]:0); return r; }
	static float[] t(float x,float y,float z){return new float[]{1,0,0,x,0,1,0,y,0,0,1,z};}
	static float[] s(float x,float y,float z){return new float[]{x,0,0,0,0,y,0,0,0,0,z,0};}
	static float[] r(char a,double deg){float c=(float)Math.cos(Math.toRadians(deg)),s=(float)Math.sin(Math.toRadians(deg));return a=='x'?new float[]{1,0,0,0,0,c,-s,0,0,s,c,0}:a=='y'?new float[]{c,0,s,0,0,1,0,0,-s,0,c,0}:new float[]{c,-s,0,0,s,c,0,0,0,0,1,0};}
	static float[] chain(float[]... m){float[] q=m[0];for(int i=1;i<m.length;i++)q=mul(q,m[i]);return q;}
	static void draw(List<Quad> q,float[] m,boolean persp){for(Quad k:q){float[][] v=new float[4][];for(int i=0;i<4;i++){float[] p=ArmPose.apply(m,k.pos[i*3],k.pos[i*3+1],k.pos[i*3+2]);float f=(float)(H/2/Math.tan(Math.toRadians(35)));if(persp){float Z=Math.min(p[2],-0.05f);v[i]=new float[]{W/2-p[0]/Z*f,H/2+p[1]/Z*f,-1/Z};}else v[i]=new float[]{W/2+p[0],H/2-p[1],p[2]};}
		float nx=m[0]*k.nx+m[1]*k.ny+m[2]*k.nz,ny=m[4]*k.nx+m[5]*k.ny+m[6]*k.nz,nz=m[8]*k.nx+m[9]*k.ny+m[10]*k.nz,l=(float)Math.sqrt(nx*nx+ny*ny+nz*nz);nx/=l;ny/=l;nz/=l;
		float L=k.glow?1:Math.min(1,0.4f+0.6f*(Math.max(0,0.16f*nx+0.81f*ny-0.57f*nz)+Math.max(0,-0.16f*nx+0.81f*ny+0.57f*nz)));tri(k,v,0,1,2,L);tri(k,v,0,2,3,L);}}
	static void tri(Quad k,float[][] v,int a,int b,int c,float L){float[] A=v[a],B=v[b],C=v[c];float d=(B[0]-A[0])*(C[1]-A[1])-(B[1]-A[1])*(C[0]-A[0]);if(Math.abs(d)<1e-5)return;int x0=(int)Math.max(0,Math.min(A[0],Math.min(B[0],C[0]))),x1=(int)Math.min(W-1,Math.max(A[0],Math.max(B[0],C[0]))+1),y0=(int)Math.max(0,Math.min(A[1],Math.min(B[1],C[1]))),y1=(int)Math.min(H-1,Math.max(A[1],Math.max(B[1],C[1]))+1);
		for(int y=y0;y<=y1;y++)for(int x=x0;x<=x1;x++){float px=x+.5f,py=y+.5f;float w1=((px-A[0])*(C[1]-A[1])-(py-A[1])*(C[0]-A[0]))/d,w2=((B[0]-A[0])*(py-A[1])-(B[1]-A[1])*(px-A[0]))/d,w0=1-w1-w2;if(w0<0||w1<0||w2<0)continue;float z=w0*A[2]+w1*B[2]+w2*C[2];int i=y*W+x;if(z<=depth[i])continue;depth[i]=z;float u=w0*k.uv[a*2]+w1*k.uv[b*2]+w2*k.uv[c*2],t=w0*k.uv[a*2+1]+w1*k.uv[b*2+1]+w2*k.uv[c*2+1];int p=tex.getRGB(Math.min(127,(int)(u*128)),Math.min(127,(int)(t*128)));out.setRGB(x,y,0xff000000|(int)((p>>16&255)*L)<<16|(int)((p>>8&255)*L)<<8|(int)((p&255)*L));}}
	static List<Quad> arm(float y0){List<Quad> l=new ArrayList<>();float[][] b={{-2,y0,-2},{2,10,2}};int[][] f={{0,1,3,2},{4,5,7,6},{0,1,5,4},{2,3,7,6},{0,2,6,4},{1,3,7,5}};float[][] n={{0,0,-1},{0,0,1},{0,-1,0},{0,1,0},{-1,0,0},{1,0,0}};for(int g=0;g<6;g++){Quad q=new Quad();for(int i=0;i<4;i++){for(int j=0;j<3;j++)q.pos[i*3+j]=b[f[g][i]>>j&1][j];q.uv[i*2]=.85f;q.uv[i*2+1]=.4f;}q.nx=n[g][0];q.ny=n[g][1];q.nz=n[g][2];l.add(q);}return l;}
	static void all(float[] m,boolean persp,float open,float y0){if(y0<5)draw(arm(y0),m,persp);GauntletDrawer.draw(open,0.3f,(mesh,x)->draw(mesh,mul(m,x),persp));}
	static void begin(int bg){out=new BufferedImage(W,H,1);depth=new float[W*H];Arrays.fill(depth,-1e9f);for(int i=0;i<W*H;i++)out.setRGB(i%W,i/W,bg);}
	static void fp(Anim a,float p,float open,int lead){begin(0x7f97ab);float[] R=ArmPose.matrix(a,lead!=1,p,open,false),L=ArmPose.matrix(a,lead!=0,p,open,true);all(R,true,open,-26);all(mul(s(-1,1,1),L),true,open,-26);}
	public static void main(String[] x)throws Exception{tex=ImageIO.read(new File("src/main/resources/assets/forearm_saw_gauntlet/textures/entity/gauntlet.png"));
		Object[][] f={{0},{1},{2},{Anim.NONE,0f,0f,2},{Anim.NONE,0f,1f,2},{Anim.DASH,.5f,1f,0},{Anim.SWING,.3f,1f,0},{Anim.SWING,.44f,1f,0},{Anim.SWING,.52f,1f,0},{Anim.SWING,.6f,1f,0},{Anim.SWING,.48f,1f,1},{Anim.RETURN,.4f,1f,0},{Anim.OVERLOAD,.28f,1f,2},{Anim.OVERLOAD,.45f,1f,2},{Anim.RETRACT,.4f,.5f,2}};
		BufferedImage sh=new BufferedImage(W*3,H*5,1);for(int i=0;i<f.length;i++){if(f[i].length==1){begin(0x7f97ab);float k=(Integer)f[i][0]==0?0:1;float[] v=(Integer)f[i][0]<2?chain(r('x',38),r('z',-128),s(15,15,15),r('y',180),t(0,-5,0)):chain(r('x',10),r('y',-60),r('z',180),s(16,16,16),t(0,-5,0));if((Integer)f[i][0]<2)v=chain(r('x',52),r('z',50),s(15,15,15),r('y',0),t(0,-5,0));all(v,false,k,-9);}else fp((Anim)f[i][0],(Float)f[i][1],(Float)f[i][2],(Integer)f[i][3]);sh.getGraphics().drawImage(out,i%3*W,i/3*H,null);}
		ImageIO.write(sh,"png",new File(x[0]));
		if(x.length>1){begin(0);all(chain(r('x',24),r('y',180),r('z',-44),s(17.5f,17.5f,17.5f),t(1.2f,-4.6f,0)),false,1,9);BufferedImage ic=new BufferedImage(H,H,2);for(int i=0;i<H;i++)for(int j=0;j<H;j++){int u=j+(W-H)/2;if(depth[i*W+u]>-1e8)ic.setRGB(j,i,out.getRGB(u,i));}java.awt.Image q=ic.getScaledInstance(256,256,4);BufferedImage o=new BufferedImage(256,256,2);o.getGraphics().drawImage(q,0,0,null);ImageIO.write(o,"png",new File(x[1]));}}
}
