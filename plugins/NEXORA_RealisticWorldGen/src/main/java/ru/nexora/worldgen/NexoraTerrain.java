package ru.nexora.worldgen;

/**
 * Stateless terrain model of the NEXORA world: continents, deep oceans,
 * mountain ranges, valleys, rivers and deterministic underground cave systems.
 *
 * <p>Every value is a pure function of seed and coordinates, so neighbouring
 * chunks always agree and cave tunnels do not stop at chunk borders.
 */
public final class NexoraTerrain {
    public static final int SEA_LEVEL = 62;
    public static final int OUT_HEIGHT = 0;
    public static final int OUT_RIVER = 1;
    public static final int OUT_MOUNTAIN = 2;
    public static final int OUT_CONTINENT = 3;
    public static final int OUT_LAKE = 4;
    public static final int OUT_COUNT = 5;

    private static final double SPAWN_X = 64.0, SPAWN_Z = 64.0;
    private static final double[] SX = {-1.00,-0.70,-0.52,-0.42,-0.32,-0.22,-0.12,-0.04,0.03,0.12,0.35,0.70,1.00};
    private static final double[] SY = {-46,-42,-34,-12,30,44,52,59,64,70,82,98,112};
    private static final double[] SM = new double[SX.length];

    static {
        int n=SX.length; double[] d=new double[n-1];
        for(int k=0;k<n-1;k++) d[k]=(SY[k+1]-SY[k])/(SX[k+1]-SX[k]);
        SM[0]=d[0]; SM[n-1]=d[n-2];
        for(int k=1;k<n-1;k++) SM[k]=(d[k-1]*d[k]<=0)?0.0:(d[k-1]+d[k])*0.5;
        for(int k=0;k<n-1;k++) {
            if(d[k]==0.0){SM[k]=0.0;SM[k+1]=0.0;continue;}
            double a=SM[k]/d[k],b=SM[k+1]/d[k],s=a*a+b*b;
            if(s>9.0){double t=3.0/Math.sqrt(s);SM[k]=t*a*d[k];SM[k+1]=t*b*d[k];}
        }
    }

    private final long sCont,sEros,sRange,sRidge,sValley,sRiver,sWarpA,sWarpB,sHill,sFine,sSeabed,sPatch,sSnow,sLake;
    private final long sCaveA,sCaveB,sCaveRoom,sCaveLake,sCaveGrand,sCaveFall,sClimate,sCaveBiome;
    public NexoraTerrain(long seed) {
        sCont=mix(seed,1);sEros=mix(seed,2);sRange=mix(seed,3);sRidge=mix(seed,4);
        sValley=mix(seed,5);sRiver=mix(seed,6);sWarpA=mix(seed,7);sWarpB=mix(seed,8);
        sHill=mix(seed,9);sFine=mix(seed,10);sSeabed=mix(seed,11);sPatch=mix(seed,12);sSnow=mix(seed,13);sLake=mix(seed,14);
        sCaveA=mix(seed,15);sCaveB=mix(seed,16);sCaveRoom=mix(seed,17);sCaveLake=mix(seed,18);sCaveGrand=mix(seed,19);sCaveFall=mix(seed,20);sClimate=mix(seed,21);sCaveBiome=mix(seed,22);
    }

    public void sample(int x,int z,double[] out) {
        double dxs=x-SPAWN_X,dzs=z-SPAWN_Z;
        double spawnW=1.0-smooth(Math.sqrt(dxs*dxs+dzs*dzs),120.0,950.0);
        double wx=x+150.0*fbm(x/800.0,z/800.0,sWarpA,3);
        double wz=z+150.0*fbm(x/800.0,z/800.0,sWarpB,3);
        double c=clamp(CONT_GAIN*fbm(wx/2800.0,wz/2800.0,sCont,5)+CONT_OFFSET,-1.0,1.0);
        c=c*(1.0-spawnW)+0.14*spawnW;
        double base=spline(c),land=smooth(c,-0.02,0.18),oceanW=smooth(-c,0.10,0.40);
        double e=fbm(wx/1500.0,wz/1500.0,sEros,4);
        double rangeN=fbm(wx/2000.0+31.7,wz/2000.0-12.9,sRange,3);
        double mask=smooth(0.5*(-e)+0.5*rangeN,MASK_LO,MASK_HI);
        double mountainW=land*mask*(1.0-smooth(spawnW,0.15,0.75));
        double ridge=ridged(wx/520.0,wz/520.0,sRidge,6);
        double valley=smooth(fbm(wx/900.0+7.7,wz/900.0+3.1,sValley,3),0.10,0.55);
        double shape=Math.pow(clamp(ridge,0.0,1.0),1.35)*(1.0-0.55*valley);
        double mountain=mountainW*(26.0+190.0*shape);
        mountain+=mountainW*9.0*fbm(wx/55.0,wz/55.0,sFine,3);
        double rough=smooth(-e,-0.30,0.50);
        double coastCalm=0.30+0.70*smooth(Math.abs(base-SEA_LEVEL),3.0,16.0);
        double hills=fbm(wx/230.0,wz/230.0,sHill,4)*(3.0+14.0*rough)*land*coastCalm;
        hills+=fbm(wx/38.0,wz/38.0,sFine^0x5DEECE66DL,2)*1.8*land*coastCalm;
        double seabed=fbm(wx/320.0,wz/320.0,sSeabed,3)*8.0*oceanW;
        seabed-=10.0*smooth(-c,0.55,0.90);
        double h=base+hills+mountain+seabed;
        double rn=Math.abs(fbm(wx/1100.0,wz/1100.0,sRiver,3));
        double lowland=(1.0-smooth(h,76.0,108.0))*smooth(c,0.01,0.10)*(1.0-0.85*spawnW);
        double lakeNoise=fbm(wx/680.0+19.3,wz/680.0-41.7,sLake,3);
        double lake=smooth(lakeNoise,0.12,0.48)*lowland;
        h-=9.0*lake;
        double channel=(1.0-smooth(rn,0.0,RIVER_WIDTH))*lowland;
        double wide=(1.0-smooth(rn,0.0,RIVER_WIDTH*3.6))*lowland;
        h-=5.0*wide;
        double bed=SEA_LEVEL-3.0-2.0*channel;
        if(h>bed) h-=(h-bed)*smooth(channel,0.0,0.85);
        if(h>270.0) h=270.0+(h-270.0)*0.55;
        out[OUT_HEIGHT]=h;out[OUT_RIVER]=channel;out[OUT_MOUNTAIN]=mountainW;out[OUT_CONTINENT]=c;out[OUT_LAKE]=lake;
    }

    /** True for winding tunnels, side passages or chambers at this block coordinate. */
    public boolean isCave(int x,int y,int z) {
        if(y<6||y>220)return false;
        // Reuse the chamber fields as low-frequency domain warps: no extra noise passes.
        double room=noise3D(x*0.012,y*0.016,z*0.012,sCaveRoom);
        double grand=noise3D(x*0.0075,y*0.010,z*0.0075,sCaveGrand);
        double wx=x+room*9.0,wy=y+grand*6.0,wz=z-room*9.0;
        double a=noise3D(wx*0.034,wy*0.043,wz*0.034,sCaveA);
        double b=noise3D(wx*0.034+37.2,wy*0.043-19.4,wz*0.034+81.6,sCaveB);
        double roomDetail=noise3D(x*0.026+113.0,y*0.031+47.0,z*0.026-29.0,sCaveB);
        boolean tunnel=Math.abs(a)<0.070&&Math.abs(b)<0.105;
        boolean chamber=room>0.48&&roomDetail>-0.28;
        double grandDetail=noise3D(x*0.015+71.0,y*0.020-33.0,z*0.015-51.0,sCaveB);
        // Broad chambers form cathedral-sized halls. A slightly softer boundary
        // gives them irregular alcoves instead of isolated round bubbles.
        boolean grandChamber=grand>0.54&&grandDetail>-0.24;
        // Wide, gently winding connectors join nearby halls into a traversable
        // network while remaining narrower than the chambers themselves.
        boolean grandPassage=grand>0.48&&Math.abs(a)<0.092&&Math.abs(b)<0.132;
        // A narrower threshold adds occasional branches from the main tunnel network.
        boolean sidePassage=Math.abs(a)<0.040&&Math.abs(b)<0.155&&room>-0.12;
        return tunnel||sidePassage||chamber||grandChamber||grandPassage;
    }

    /** True inside deterministic water pockets in large underground chambers. */
    public boolean isUndergroundLake(int x,int y,int z) {
        if(y<6||y>52)return false;
        double room=noise3D(x*0.012,y*0.016,z*0.012,sCaveRoom);
        double roomDetail=noise3D(x*0.026+113.0,y*0.031+47.0,z*0.026-29.0,sCaveB);
        double basin=noise3D(x*0.010+61.0,y*0.014-23.0,z*0.010+17.0,sCaveLake);
        return room>0.48&&roomDetail>-0.28&&basin>-0.18;
    }

    /** Narrow vertical water columns in selected large chambers, forming underground falls. */
    public boolean isUndergroundWaterfall(int x,int y,int z) {
        if(y<18||y>54)return false;
        double grand=noise3D(x*0.0075,y*0.010,z*0.0075,sCaveGrand);
        double detail=noise3D(x*0.015+71.0,y*0.020-33.0,z*0.015-51.0,sCaveB);
        if(grand<=0.56||detail<=-0.20)return false;
        double column=noise(x*0.045+13.0,z*0.045-29.0,sCaveFall);
        double branch=noise(x*0.045-47.0,z*0.045+61.0,sCaveFall^0x5DEECE66DL);
        return column>0.78&&branch>0.05;
    }

    /**
     * Underground region type: 0 normal, 1 fungal grotto, 2 crystal cavern,
     * 3 grand stone hall. Values are seed-stable and continuous across chunks.
     */
    public int undergroundBiome(int x,int y,int z) {
        if(y<14||y>58)return 0;
        // One extra 3D noise sample per decorated cave block; keep this pass lightweight.
        double region=noise3D(x*0.0085+29.0,y*0.012+11.0,z*0.0085-43.0,sCaveBiome);
        if(region>0.72)return 3;
        if(region>0.28)return 1;
        if(region<-0.30)return 2;
        return 0;
    }

    public double snowLine(int x,int z){return 172.0+22.0*fbm(x/170.0,z/170.0,sSnow,3);}
    /** Broad climate zones used to form large, seed-stable dry regions. */
    public double climate(int x,int z){return fbm(x/1450.0+23.7,z/1450.0-57.2,sClimate,4);}
    public double patch(int x,int z){return fbm(x/34.0,z/34.0,sPatch,2);}
    static final double CONT_GAIN=1.55,CONT_OFFSET=0.02,MASK_LO=-0.06,MASK_HI=0.20,RIVER_WIDTH=0.017;

    private static double spline(double c) {
        int n=SX.length;if(c<=SX[0])return SY[0];if(c>=SX[n-1])return SY[n-1];
        int k=0;while(c>SX[k+1])k++;
        double h=SX[k+1]-SX[k],t=(c-SX[k])/h,t2=t*t,t3=t2*t;
        return (2*t3-3*t2+1)*SY[k]+(t3-2*t2+t)*h*SM[k]+(-2*t3+3*t2)*SY[k+1]+(t3-t2)*h*SM[k+1];
    }
    static double smooth(double v,double lo,double hi){double t=clamp((v-lo)/(hi-lo),0.0,1.0);return t*t*(3.0-2.0*t);}
    private static double clamp(double v,double lo,double hi){return v<lo?lo:(v>hi?hi:v);}
    static double fbm(double x,double z,long seed,int octaves){
        double sum=0,amp=1,norm=0,freq=1;
        for(int i=0;i<octaves;i++){sum+=amp*noise(x*freq+i*47.31,z*freq+i*91.17,seed+i*0x9E3779B1L);norm+=amp;amp*=0.5;freq*=2.03;}
        return sum/norm;
    }
    static double ridged(double x,double z,long seed,int octaves){
        double sum=0,amp=1,norm=0,freq=1,weight=1;
        for(int i=0;i<octaves;i++){double n=noise(x*freq+i*31.17,z*freq+i*73.91,seed+i*0x7F4A7C15L);double s=1.0-Math.abs(n);s*=s;s*=weight;weight=clamp(s*2.0,0.0,1.0);sum+=s*amp;norm+=amp;amp*=0.5;freq*=2.07;}
        return sum/norm;
    }
    static double noise(double x,double z,long seed){
        int x0=floor(x),z0=floor(z);double fx=x-x0,fz=z-z0,u=quintic(fx),v=quintic(fz);
        double n00=grad(x0,z0,seed,fx,fz),n10=grad(x0+1,z0,seed,fx-1.0,fz);
        double n01=grad(x0,z0+1,seed,fx,fz-1.0),n11=grad(x0+1,z0+1,seed,fx-1.0,fz-1.0);
        double a=n00+(n10-n00)*u,b=n01+(n11-n01)*u;return (a+(b-a)*v)*1.41421356;
    }
    private static double noise3D(double x,double y,double z,long seed){
        int x0=floor(x),y0=floor(y),z0=floor(z);
        double fx=quintic(x-x0),fy=quintic(y-y0),fz=quintic(z-z0);
        double c000=value(x0,y0,z0,seed),c100=value(x0+1,y0,z0,seed);
        double c010=value(x0,y0+1,z0,seed),c110=value(x0+1,y0+1,z0,seed);
        double c001=value(x0,y0,z0+1,seed),c101=value(x0+1,y0,z0+1,seed);
        double c011=value(x0,y0+1,z0+1,seed),c111=value(x0+1,y0+1,z0+1,seed);
        double x00=lerp(c000,c100,fx),x10=lerp(c010,c110,fx);
        double x01=lerp(c001,c101,fx),x11=lerp(c011,c111,fx);
        return lerp(lerp(x00,x10,fy),lerp(x01,x11,fy),fz);
    }
    private static double value(int x,int y,int z,long seed){
        long h=seed+x*0x9E3779B97F4A7C15L+y*0xC2B2AE3D27D4EB4FL+z*0x165667B19E3779F9L;
        h=(h^(h>>>30))*0xBF58476D1CE4E5B9L;h=(h^(h>>>27))*0x94D049BB133111EBL;h^=h>>>31;
        return ((h>>>11)*0x1.0p-52)-1.0;
    }
    private static double lerp(double a,double b,double t){return a+(b-a)*t;}
    private static final double[] GX=new double[16],GZ=new double[16];
    static {for(int i=0;i<16;i++){double a=i*(Math.PI*2.0/16.0);GX[i]=Math.cos(a);GZ[i]=Math.sin(a);}}
    private static double grad(int ix,int iz,long seed,double dx,double dz){int g=(int)(hash(ix,iz,seed)>>>60);return GX[g]*dx+GZ[g]*dz;}
    private static long hash(int x,int z,long seed){long h=seed+x*0x9E3779B97F4A7C15L+z*0xC2B2AE3D27D4EB4FL;h^=h>>>33;h*=0xFF51AFD7ED558CCDL;h^=h>>>33;h*=0xC4CEB9FE1A85EC53L;h^=h>>>33;return h;}
    private static long mix(long seed,int k){long h=seed+k*0x9E3779B97F4A7C15L;h=(h^(h>>>30))*0xBF58476D1CE4E5B9L;h=(h^(h>>>27))*0x94D049BB133111EBL;return h^(h>>>31);}
    private static double quintic(double t){return t*t*t*(t*(t*6.0-15.0)+10.0);}
    private static int floor(double v){int i=(int)v;return v<i?i-1:i;}
}