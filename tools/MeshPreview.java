import com.kinetic_ripper.client.render.RipperMesh;
import com.kinetic_ripper.client.render.RipperMesh.Quad;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import javax.imageio.ImageIO;

/** 게임 밖에서 건틀릿 모양을 확인하는 간단한 렌더러. */
public class MeshPreview {
	static BufferedImage tex; static int W = 996, H = 560; static float[] depth; static BufferedImage out;
	static float[] id() { return new float[] {1,0,0,0, 0,1,0,0, 0,0,1,0}; }
	static float[] mul(float[] a, float[] b) { float[] r = new float[12]; for (int i=0;i<3;i++) for (int j=0;j<4;j++) { r[i*4+j]=a[i*4]*b[j]+a[i*4+1]*b[4+j]+a[i*4+2]*b[8+j]+(j==3?a[i*4+3]:0);} return r; }
	static float[] t(float x,float y,float z){return new float[]{1,0,0,x,0,1,0,y,0,0,1,z};}
	static float[] s(float k){return new float[]{k,0,0,0,0,k,0,0,0,0,k,0};}
	static float[] rot(char a,double deg){float c=(float)Math.cos(Math.toRadians(deg)),s=(float)Math.sin(Math.toRadians(deg));return a=='x'?new float[]{1,0,0,0,0,c,-s,0,0,s,c,0}:a=='y'?new float[]{c,0,s,0,0,1,0,0,-s,0,c,0}:new float[]{c,-s,0,0,s,c,0,0,0,0,1,0};}
	static float[] chain(float[]... m){float[] r=id();for(float[] x:m)r=mul(r,x);return r;}
	static void draw(List<Quad> q,float[] m,boolean persp){for(Quad k:q){float[][] v=new float[4][];for(int i=0;i<4;i++){float x=k.pos[i*3],y=k.pos[i*3+1],z=k.pos[i*3+2];float X=m[0]*x+m[1]*y+m[2]*z+m[3],Y=m[4]*x+m[5]*y+m[6]*z+m[7],Z=m[8]*x+m[9]*y+m[10]*z+m[11];float f=(float)(H/2/Math.tan(Math.toRadians(35)));if(persp){if(Z>-0.05f){v=null;break;}v[i]=new float[]{W/2+X/-Z*f,H/2-Y/-Z*f,-1/Z};}else v[i]=new float[]{W/2+X,H/2-Y,Z};}
		if(v==null)continue;float nx=m[0]*k.nx+m[1]*k.ny+m[2]*k.nz,ny=m[4]*k.nx+m[5]*k.ny+m[6]*k.nz,nz=m[8]*k.nx+m[9]*k.ny+m[10]*k.nz;float l=(float)Math.sqrt(nx*nx+ny*ny+nz*nz);nx/=l;ny/=l;nz/=l;
		float L=Math.min(1,0.4f+0.6f*(Math.max(0,0.16f*nx+0.81f*ny-0.57f*nz)+Math.max(0,-0.16f*nx+0.81f*ny+0.57f*nz)));
		tri(k,v,0,1,2,L);tri(k,v,0,2,3,L);}}
	static void tri(Quad k,float[][] v,int a,int b,int c,float L){float[] A=v[a],B=v[b],C=v[c];float d=(B[0]-A[0])*(C[1]-A[1])-(B[1]-A[1])*(C[0]-A[0]);if(Math.abs(d)<1e-5)return;int x0=(int)Math.max(0,Math.min(A[0],Math.min(B[0],C[0]))),x1=(int)Math.min(W-1,Math.max(A[0],Math.max(B[0],C[0]))+1),y0=(int)Math.max(0,Math.min(A[1],Math.min(B[1],C[1]))),y1=(int)Math.min(H-1,Math.max(A[1],Math.max(B[1],C[1]))+1);
		for(int y=y0;y<=y1;y++)for(int x=x0;x<=x1;x++){float px=x+.5f,py=y+.5f;float w1=((px-A[0])*(C[1]-A[1])-(py-A[1])*(C[0]-A[0]))/d,w2=((B[0]-A[0])*(py-A[1])-(B[1]-A[1])*(px-A[0]))/d,w0=1-w1-w2;if(w0<0||w1<0||w2<0)continue;float z=w0*A[2]+w1*B[2]+w2*C[2];int i=y*W+x;if(z<=depth[i])continue;depth[i]=z;float u=w0*k.uv[a*2]+w1*k.uv[b*2]+w2*k.uv[c*2],t=w0*k.uv[a*2+1]+w1*k.uv[b*2+1]+w2*k.uv[c*2+1];int p=tex.getRGB(Math.min(tex.getWidth()-1,(int)(u*tex.getWidth())),Math.min(tex.getHeight()-1,(int)(t*tex.getHeight())));out.setRGB(x,y,0xff000000|(int)((p>>16&255)*L)<<16|(int)((p>>8&255)*L)<<8|(int)((p&255)*L));}}
	static List<Quad> arm(){List<Quad> l=new ArrayList<>();float[][] b={{-2,-2,-2},{2,10,2}};int[][] f={{0,1,3,2},{4,5,7,6},{0,1,5,4},{2,3,7,6},{0,2,6,4},{1,3,7,5}};for(int[] g:f){Quad q=new Quad();float[] c=new float[3];for(int i=0;i<4;i++)for(int j=0;j<3;j++){q.pos[i*3+j]=b[g[i]>>j&1][j];c[j]+=q.pos[i*3+j]/4;}for(int i=0;i<4;i++){q.uv[i*2]=.12f;q.uv[i*2+1]=.62f;}q.nx=Math.abs(c[0])>1.9?Math.signum(c[0]):0;q.nz=q.nx==0&&Math.abs(c[2])>1.9?Math.signum(c[2]):0;q.ny=q.nx==0&&q.nz==0?(c[1]>4?1:-1):0;l.add(q);}return l;}
	static void all(float[] m,boolean p,boolean arm){if(arm)draw(arm(),m,p);draw(RipperMesh.BODY,m,p);float[] a=RipperMesh.MAIN_SAW_AXLE;draw(RipperMesh.MAIN_SAW,chain(m,t(a[0],a[1],a[2])),p);a=RipperMesh.SIDE_SAW_AXLE;draw(RipperMesh.SIDE_SAW,chain(m,t(a[0],a[1],a[2])),p);draw(RipperMesh.SIDE_SAW,chain(m,t(-a[0],a[1],a[2])),p);a=RipperMesh.SPOOL_AXLE;draw(RipperMesh.SPOOL,chain(m,t(a[0],a[1],a[2])),p);a=RipperMesh.GAUGE_CENTER;draw(RipperMesh.NEEDLE,chain(m,t(a[0],a[1],a[2]),rot('z',40)),p);a=RipperMesh.HOOK_BASE;draw(RipperMesh.HOOK,chain(m,t(a[0],a[1],a[2])),p);}
	static void begin(int bg){out=new BufferedImage(W,H,1);depth=new float[W*H];Arrays.fill(depth,-1e9f);for(int i=0;i<W*H;i++)out.setRGB(i%W,i/W,bg);}
	public static void main(String[] x)throws Exception{tex=ImageIO.read(new File("src/main/resources/assets/kinetic_ripper/textures/entity/kinetic_ripper.png"));BufferedImage sheet=new BufferedImage(W*2,H*2,1);
		for(int n=0;n<4;n++){begin(0x7f97ab);if(n==0)all(chain(rot('x',15),rot('y',50),s(26),rot('z',180),t(0,-6,1)),false,true);if(n==1)all(chain(rot('x',15),rot('y',-125),s(26),rot('z',180),t(0,-6,1)),false,true);
		if(n==2){float k=1/16f;all(chain(t(0.56f,-0.42f,-0.98f),rot('y',16),rot('x',15),rot('z',180-16),rot('x',-90),s(k*.8f),t(0,-7,0)),true,true);}
		if(n==3)all(chain(rot('x',22),rot('y',38),rot('z',-42),s(27),rot('z',180),rot('y',-90),t(0,-8.2f,1.2f)),false,false);
		sheet.getGraphics().drawImage(out,n%2*W,n/2*H,null);if(n==3){BufferedImage ic=new BufferedImage(W,H,2);for(int i=0;i<W*H;i++)ic.setRGB(i%W,i/W,depth[i]>-1e8?out.getRGB(i%W,i/W):0);BufferedImage o=new BufferedImage(256,256,2);java.awt.Graphics2D g=o.createGraphics();g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);g.drawImage(ic.getSubimage((W-H)/2,0,H,H),0,0,256,256,null);ImageIO.write(o,"png",new File("src/main/resources/assets/kinetic_ripper/icon.png"));}}
		ImageIO.write(sheet,"png",new File(x[0]));}
}
