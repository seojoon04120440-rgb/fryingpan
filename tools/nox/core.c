#include <math.h>
#include <stdlib.h>
#include <string.h>
#include <stdint.h>
typedef struct{float inv[12];float h[3];}Box; // inv maps world->local(centered)
static inline int hit(const Box*b,const float*o,const float*d,float tmax){
 float t0=1e-3f,t1=tmax;
 for(int k=0;k<3;k++){const float*m=b->inv+4*k;float lo=m[0]*o[0]+m[1]*o[1]+m[2]*o[2]+m[3],ld=m[0]*d[0]+m[1]*d[1]+m[2]*d[2];
  if(fabsf(ld)<1e-7f){if(fabsf(lo)>b->h[k])return 0;continue;}
  float i=1.f/ld,a=(-b->h[k]-lo)*i,c=(b->h[k]-lo)*i; if(a>c){float t=a;a=c;c=t;} if(a>t0)t0=a; if(c<t1)t1=c; if(t0>t1)return 0;}
 return 1;}
static uint32_t rs=1;static float rnd(){rs^=rs<<13;rs^=rs>>17;rs^=rs<<5;return (rs&0xffffff)/16777216.f;}
void ao(int n,const float*p,const float*nr,int nb,const Box*b,int rays,float R,float*out){
 float*c=malloc(nb*4*sizeof(float));
 for(int i=0;i<nb;i++){ // center = -R^T t ; radius
  const float*m=b[i].inv; for(int k=0;k<3;k++)c[4*i+k]=-(m[k]*m[3]+m[4+k]*m[7]+m[8+k]*m[11]);
  c[4*i+3]=sqrtf(b[i].h[0]*b[i].h[0]+b[i].h[1]*b[i].h[1]+b[i].h[2]*b[i].h[2]);}
 int*cand=malloc(nb*sizeof(int));
 for(int i=0;i<n;i++){const float*q=p+3*i,*N=nr+3*i;int nc=0;
  for(int j=0;j<nb;j++){float dx=c[4*j]-q[0],dy=c[4*j+1]-q[1],dz=c[4*j+2]-q[2],r=R+c[4*j+3];if(dx*dx+dy*dy+dz*dz<r*r)cand[nc++]=j;}
  float o[3]={q[0]+N[0]*.02f,q[1]+N[1]*.02f,q[2]+N[2]*.02f};float occ=0;
  for(int k=0;k<rays;k++){float u=(k+rnd())/rays,v=rnd()*6.2831853f,s=sqrtf(u),z=sqrtf(1-u);
   float t[3];if(fabsf(N[0])<.8f){t[0]=0;t[1]=N[2];t[2]=-N[1];}else{t[0]=-N[2];t[1]=0;t[2]=N[0];}
   float l=1/sqrtf(t[0]*t[0]+t[1]*t[1]+t[2]*t[2]);for(int a=0;a<3;a++)t[a]*=l;
   float bt[3]={N[1]*t[2]-N[2]*t[1],N[2]*t[0]-N[0]*t[2],N[0]*t[1]-N[1]*t[0]};float d[3];
   for(int a=0;a<3;a++)d[a]=t[a]*s*cosf(v)+bt[a]*s*sinf(v)+N[a]*z;
   for(int j=0;j<nc;j++)if(hit(b+cand[j],o,d,R)){occ+=1;break;}}
  out[i]=1-occ/rays;}
 free(c);free(cand);}
void inside(int n,const float*p,const int*own,int nb,const Box*b,float eps,uint8_t*out){
 for(int i=0;i<n;i++){out[i]=0;for(int j=0;j<nb&&!out[i];j++){if(j==own[i])continue;int in=1;for(int k=0;k<3;k++){const float*m=b[j].inv+4*k;
  if(fabsf(m[0]*p[3*i]+m[1]*p[3*i+1]+m[2]*p[3*i+2]+m[3])>b[j].h[k]-eps){in=0;break;}}if(in)out[i]=1;}}}
// tris: 9 clip-ish view pos(x,y,z view space, -z forward) 6 uv(px) 3 shade ; tex index
void raster(int W,int H,float*zb,float*col,int nt,const float*T,const int*ti,uint8_t**tex,const int*tw,const int*th,float f){
 for(int t=0;t<nt;t++){const float*v=T+18*t;float P[4][5];int m=0;float V[3][5];
  for(int i=0;i<3;i++){V[i][0]=v[3*i];V[i][1]=v[3*i+1];V[i][2]=-v[3*i+2];V[i][3]=v[9+2*i];V[i][4]=v[10+2*i];}
  const float nz=.4f;
  for(int i=0;i<3;i++){float*a=V[i],*b=V[(i+1)%3];if(a[2]>=nz)memcpy(P[m++],a,20);
   if((a[2]>=nz)!=(b[2]>=nz)){float k=(nz-a[2])/(b[2]-a[2]);for(int q=0;q<5;q++)P[m][q]=a[q]+k*(b[q]-a[q]);m++;}}
  if(m<3)continue;const uint8_t*tx=tex[ti[t]];int w=tw[ti[t]],h=th[ti[t]];
  for(int s=1;s+1<m;s++){float*A=P[0],*B=P[s],*C=P[s+1];float X[3],Y[3],Z[3];float*Q[3]={A,B,C};
   for(int i=0;i<3;i++){X[i]=W*.5f+Q[i][0]/Q[i][2]*f;Y[i]=H*.5f-Q[i][1]/Q[i][2]*f;Z[i]=1/Q[i][2];}
   float ar=(X[1]-X[0])*(Y[2]-Y[0])-(X[2]-X[0])*(Y[1]-Y[0]);if(fabsf(ar)<1e-6f)continue;
   int x0=fmaxf(0,floorf(fminf(X[0],fminf(X[1],X[2])))),x1=fminf(W-1,ceilf(fmaxf(X[0],fmaxf(X[1],X[2]))));
   int y0=fmaxf(0,floorf(fminf(Y[0],fminf(Y[1],Y[2])))),y1=fminf(H-1,ceilf(fmaxf(Y[0],fmaxf(Y[1],Y[2]))));
   for(int y=y0;y<=y1;y++)for(int x=x0;x<=x1;x++){float px=x+.5f,py=y+.5f;
    float a=((X[1]-px)*(Y[2]-py)-(X[2]-px)*(Y[1]-py))/ar,b=((X[2]-px)*(Y[0]-py)-(X[0]-px)*(Y[2]-py))/ar,c=1-a-b;
    if(a<0||b<0||c<0)continue;float iz=a*Z[0]+b*Z[1]+c*Z[2];if(iz<=zb[y*W+x])continue;
    float u=(a*A[3]*Z[0]+b*B[3]*Z[1]+c*C[3]*Z[2])/iz,vv=(a*A[4]*Z[0]+b*B[4]*Z[1]+c*C[4]*Z[2])/iz;
    int ui=(int)floorf(u),vi=(int)floorf(vv);ui=ui<0?0:ui>=w?w-1:ui;vi=vi<0?0:vi>=h?h-1:vi;const uint8_t*k=tx+4*(vi*w+ui);
    if(k[3]<26)continue;zb[y*W+x]=iz;for(int q=0;q<3;q++)col[3*(y*W+x)+q]=k[q]*v[15+q];}}}}
