package ru.nexora.worldgen;

import cn.nukkit.level.format.generic.BaseFullChunk;
import cn.nukkit.blockentity.BlockEntity;
import cn.nukkit.blockentity.BlockEntityChest;
import cn.nukkit.item.Item;
import cn.nukkit.math.Vector3;
import cn.nukkit.level.generator.Normal;
import java.util.Map;
import java.util.logging.Logger;

/** Applies deterministic NEXORA terrain and underground caves after native chunk generation. */
public final class NexoraGenerator extends Normal {
    private static final Logger LOG=Logger.getLogger("NEXORA-WorldGen");
    private static final int SEA=NexoraTerrain.SEA_LEVEL,GRID=18;
    private static final int B_BEDROCK=7,B_SAND=12,B_GRAVEL=13,B_SNOW=80,B_CLAY=82,
            B_BROWN_MUSHROOM=39,B_RED_MUSHROOM=40,B_GLOWSTONE=89,B_MYCELIUM=110,B_QUARTZ=155,
            B_COBBLESTONE=4,B_PLANKS=5,B_SAPLING=6,B_MOSSY_COBBLESTONE=48,B_TORCH=50,B_FENCE=85,
            B_STONE_BRICKS=98,B_RAIL=66,B_LOG=17,B_GLASS=20,B_CHEST=54,
            B_CRAFTING=58,B_FURNACE=61,B_STAIRS=53,B_LADDER=65,B_COBWEB=30,B_BOOKSHELF=47,B_IRON_BARS=101,B_GOLD_BLOCK=41,B_LAPIS_BLOCK=22,B_OBSIDIAN=49,B_SLAB=44,B_FARMLAND=60,B_WHEAT=59;
    private static final int BIOME_OCEAN=0,BIOME_PLAINS=1,BIOME_DESERT=2,BIOME_HILLS=3,
            BIOME_FOREST=4,BIOME_RIVER=7,BIOME_LAKE=10,BIOME_BEACH=16,BIOME_DESERT_HILLS=17,BIOME_DEEP_OCEAN=24;
    private NexoraTerrain terrain;
    private long terrainSeed;
    private boolean rangeKnown;
    private int minY=0,maxY=255,failures;
    public NexoraGenerator(){super();}
    public NexoraGenerator(Map<String,Object> options){super(options);}
    @Override public String getName(){return "nexora";}

    @Override public void generateChunk(int chunkX,int chunkZ){
        super.generateChunk(chunkX,chunkZ);
        BaseFullChunk chunk=getChunkManager().getChunk(chunkX,chunkZ);
        if(chunk==null)return;
        try{shape(chunk,chunkX,chunkZ);}
        catch(RuntimeException exception){
            if(failures++<3)LOG.log(java.util.logging.Level.SEVERE,
                    "NEXORA terrain pass failed for chunk "+chunkX+","+chunkZ+"; vanilla terrain kept",exception);
        }
    }

    private void shape(BaseFullChunk chunk,int chunkX,int chunkZ){
        long seed=getChunkManager().getSeed();
        if(terrain==null||terrainSeed!=seed){terrain=new NexoraTerrain(seed);terrainSeed=seed;}
        if(!rangeKnown)detectBuildRange(chunk);
        final NexoraTerrain t=terrain;final int lo=minY,hi=maxY,baseX=chunkX<<4,baseZ=chunkZ<<4;
        double[] heights=new double[GRID*GRID],rivers=new double[GRID*GRID],lakes=new double[GRID*GRID],sample=new double[NexoraTerrain.OUT_COUNT];
        int[] surfaceHeights=new int[256];
        for(int gz=0;gz<GRID;gz++)for(int gx=0;gx<GRID;gx++){
            t.sample(baseX+gx-1,baseZ+gz-1,sample);
            heights[gz*GRID+gx]=sample[NexoraTerrain.OUT_HEIGHT];
            rivers[gz*GRID+gx]=sample[NexoraTerrain.OUT_RIVER];
            lakes[gz*GRID+gx]=sample[NexoraTerrain.OUT_LAKE];
        }
        for(int z=0;z<16;z++)for(int x=0;x<16;x++){
            int idx=(z+1)*GRID+(x+1);
            double slopeX=(heights[idx+1]-heights[idx-1])*0.5,slopeZ=(heights[idx+GRID]-heights[idx-GRID])*0.5;
            double slope=Math.sqrt(slopeX*slopeX+slopeZ*slopeZ);
            int target=(int)Math.round(heights[idx]);target=Math.max(lo+5,Math.min(hi-4,target));
            surfaceHeights[z*16+x]=target;
            shapeColumn(chunk,t,x,z,baseX+x,baseZ+z,target,slope,rivers[idx],lakes[idx],lo,hi);
        }
        decorateSurface(chunk,t,baseX,baseZ,surfaceHeights,rivers,lo,hi,seed);
        carveCaves(chunk,t,baseX,baseZ,surfaceHeights,lo);
        generateUndergroundStructure(chunk,seed,chunkX,chunkZ,surfaceHeights,lo,hi);
        placeCustomBlueprints(chunk,seed,chunkX,chunkZ,surfaceHeights,lo,hi);
        decorateCaves(chunk,baseX,baseZ,surfaceHeights,lo);
        decorateWaterEdges(chunk,baseX,baseZ,surfaceHeights,lo);
    }

    /**
     * Adds a richer, seed-stable surface layer. Trees stay inside their own
     * chunk, so generation order cannot leave half a canopy at chunk borders.
     */
    private void decorateSurface(BaseFullChunk chunk,NexoraTerrain t,int baseX,int baseZ,
            int[] surfaceHeights,double[] rivers,int lo,int hi,long seed){
        // Scatter flowering plants over natural grassland; avoid beaches, snow and dry biomes.
        for(int z=1;z<15;z++)for(int x=1;x<15;x++){
            int y=surfaceHeights[z*16+x],ground=chunk.getBlockId(x,y,z);
            if(ground!=GRASS||y+1>=hi||chunk.getBlockId(x,y+1,z)!=AIR)continue;
            int biome=chunk.getBiomeId(x,z);
            double climate=t.climate(baseX+x,baseZ+z);
            if(biome==BIOME_DESERT||biome==BIOME_BEACH||climate>0.40||y>=t.snowLine(baseX+x,baseZ+z))continue;
            long h=decorationHash(baseX+x,y,baseZ+z,seed^0x464C4F5745525353L);
            int roll=(int)((h&Long.MAX_VALUE)%100L);
            if(roll<2){
                int flower=(h&0x100L)==0?37:38;
                chunk.setBlockId(x,y+1,z,flower);
            }
            if(biome==BIOME_FOREST&&roll>=2&&roll<12){
                int mushroom=(h&0x200L)==0?B_BROWN_MUSHROOM:B_RED_MUSHROOM;
                chunk.setBlockId(x,y+1,z,mushroom);
                // A minority of forest mushrooms grow in tiny, irregular groups.
                if(((h>>>13)&3L)==0L){
                    int[][] offsets={{1,0},{-1,0},{0,1},{0,-1}};
                    int[] offset=offsets[(int)((h>>>21)&3L)];
                    int mx=x+offset[0],mz=z+offset[1];
                    if(mx>=1&&mx<=14&&mz>=1&&mz<=14){
                        int my=surfaceHeights[mz*16+mx];
                        if(chunk.getBiomeId(mx,mz)==BIOME_FOREST
                                &&chunk.getBlockId(mx,my,mz)==GRASS
                                &&chunk.getBlockId(mx,my+1,mz)==AIR
                                &&Math.abs(my-y)<=1)
                            chunk.setBlockId(mx,my+1,mz,mushroom);
                    }
                }
            }
        }

        // Small, occasional flower groups, similar to vanilla surface decoration.
        // Only one compact patch is attempted per chunk; most grass remains clear.
        long bloomHash=decorationHash(baseX>>4,0,baseZ>>4,seed^0x424C4F4F4D504154L);
        if((bloomHash&3L)==0L){
            int cx=2+(int)((bloomHash>>>7)&0x7fffffffL)%12;
            int cz=2+(int)((bloomHash>>>23)&0x7fffffffL)%12;
            int centerY=surfaceHeights[cz*16+cx];
            int centerBiome=chunk.getBiomeId(cx,cz);
            if((centerBiome==BIOME_FOREST||centerBiome==BIOME_PLAINS)
                    &&chunk.getBlockId(cx,centerY,cz)==GRASS){
                for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++){
                    if(dx==0&&dz==0)continue;
                    int px=cx+dx,pz=cz+dz;
                    if(px<1||px>14||pz<1||pz>14)continue;
                    int py=surfaceHeights[pz*16+px];
                    int pb=chunk.getBiomeId(px,pz);
                    if((pb!=BIOME_FOREST&&pb!=BIOME_PLAINS)||Math.abs(py-centerY)>1
                            ||chunk.getBlockId(px,py,pz)!=GRASS||chunk.getBlockId(px,py+1,pz)!=AIR
                            ||py+1>=hi||py>=t.snowLine(baseX+px,baseZ+pz)
                            ||t.climate(baseX+px,baseZ+pz)>0.38)continue;
                    long flowerHash=decorationHash(baseX+px,py,baseZ+pz,bloomHash);
                    if((flowerHash&3L)==0L)
                        chunk.setBlockId(px,py+1,pz,(flowerHash&0x100L)==0?37:38);
                }
            }
        }

        // Forest margins and riverbanks receive extra low vegetation. The river
        // mask is sampled from the same terrain pass; no water blocks are touched.
        for(int z=1;z<15;z++)for(int x=1;x<15;x++){
            int y=surfaceHeights[z*16+x],biome=chunk.getBiomeId(x,z);
            if((biome!=BIOME_FOREST&&biome!=BIOME_PLAINS)
                    ||chunk.getBlockId(x,y,z)!=GRASS||chunk.getBlockId(x,y+1,z)!=AIR
                    ||y+3>=hi||y>=t.snowLine(baseX+x,baseZ+z))continue;
            double climate=t.climate(baseX+x,baseZ+z);
            if(climate>0.38)continue;
            boolean forestEdge=false;
            for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++){
                if(dx==0&&dz==0)continue;
                int neighbor=chunk.getBiomeId(x+dx,z+dz);
                if((biome==BIOME_FOREST&&neighbor==BIOME_PLAINS)
                        ||(biome==BIOME_PLAINS&&neighbor==BIOME_FOREST))forestEdge=true;
            }
            double riverInfluence=0.0;
            for(int dz=-2;dz<=2;dz++)for(int dx=-2;dx<=2;dx++){
                int index=(z+1+dz)*18+(x+1+dx);
                if(index>=0&&index<rivers.length)riverInfluence=Math.max(riverInfluence,rivers[index]);
            }
            boolean riverBank=riverInfluence>0.16&&y<=SEA+20;
            if(!forestEdge&&!riverBank)continue;
            long edgeHash=decorationHash(baseX+x,y,baseZ+z,seed^0x454447455F464C4FL);
            int shrubRoll=(int)((edgeHash&Long.MAX_VALUE)%100L);
            int shrubChance=riverBank?(biome==BIOME_FOREST?25:13):(biome==BIOME_FOREST?15:7);
            if(shrubRoll<shrubChance)placeSurfaceBush(chunk,x,y+1,z,edgeHash,hi);
        }

        // Low leaf shrubs break up empty forest floors without replacing trees.
        long shrubHash=decorationHash(baseX>>4,0,baseZ>>4,seed^0x53485255425F4E58L);
        int shrubs=3+(int)((shrubHash>>>7)&1L);
        for(int n=0;n<shrubs;n++){
            long h=decorationHash(baseX+n*29,1,baseZ-n*41,seed^0x425553485F4E4558L);
            int x=2+(int)((h>>>9)&0x7fffffffL)%12;
            int z=2+(int)((h>>>25)&0x7fffffffL)%12;
            int y=surfaceHeights[z*16+x],biome=chunk.getBiomeId(x,z);
            if(chunk.getBlockId(x,y,z)!=GRASS||y+3>=hi)continue;
            double climate=t.climate(baseX+x,baseZ+z);
            if((biome!=BIOME_FOREST&&biome!=BIOME_PLAINS)||climate>0.34
                    ||y>=t.snowLine(baseX+x,baseZ+z))continue;
            if((h&Long.MAX_VALUE)%100L>=(biome==BIOME_FOREST?91:36))continue;
            placeSurfaceBush(chunk,x,y+1,z,h,hi);
        }

        // Small natural forest glades: suppress a few tree candidates in open,
        // irregular patches rather than distributing trees as a uniform grid.
        long gladeHash=decorationHash(baseX>>4,0,baseZ>>4,seed^0x474C4144455F4E58L);
        int gladeX=3+(int)((gladeHash>>>8)&7L),gladeZ=3+(int)((gladeHash>>>16)&7L);
        int gladeRadius=2+(int)((gladeHash>>>24)&1L);

        // Old stumps and scattered leaf litter add age and variation to forests.
        long deadwoodHash=decorationHash(baseX>>4,0,baseZ>>4,seed^0x44454144574F4F44L);
        if((deadwoodHash&3L)==0L){
            int sx=2+(int)((deadwoodHash>>>9)&0x7fffffffL)%12;
            int sz=2+(int)((deadwoodHash>>>25)&0x7fffffffL)%12;
            int sy=surfaceHeights[sz*16+sx],sb=chunk.getBiomeId(sx,sz);
            if(sb==BIOME_FOREST&&chunk.getBlockId(sx,sy,sz)==GRASS
                    &&chunk.getBlockId(sx,sy+1,sz)==AIR&&sy+2<hi){
                chunk.setBlockId(sx,sy+1,sz,B_LOG);
                if(((deadwoodHash>>>4)&1L)==0L&&chunk.getBlockId(sx,sy+2,sz)==AIR)
                    chunk.setBlockId(sx,sy+2,sz,B_LOG);
                for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++){
                    if(Math.abs(dx)+Math.abs(dz)>1)continue;
                    int lx=sx+dx,lz=sz+dz;
                    if(lx<1||lx>14||lz<1||lz>14)continue;
                    int ly=surfaceHeights[lz*16+lx];
                    if(chunk.getBlockId(lx,ly,lz)==GRASS&&chunk.getBlockId(lx,ly+1,lz)==AIR
                            &&((deadwoodHash+dx*7L+dz*11L)&3L)==0L)
                        chunk.setBlockId(lx,ly+1,lz,18);
                }
            }
        }

        // Several deterministic tree candidates per chunk; forest biomes are denser.
        long chunkHash=decorationHash(baseX>>4,0,baseZ>>4,seed^0x545245455F43414EL);
        int candidates=4+(int)((chunkHash>>>5)&1L);
        for(int n=0;n<candidates;n++){
            long h=decorationHash(baseX+n*37,0,baseZ-n*53,seed^0x4152424F525F4E58L);
            int x=2+(int)((h>>>8)&0x7fffffffL)%12;
            int z=2+(int)((h>>>24)&0x7fffffffL)%12;
            int y=surfaceHeights[z*16+x];
            int ground=chunk.getBlockId(x,y,z),biome=chunk.getBiomeId(x,z);
            if(ground!=GRASS||y+9>=hi||y<lo+2)continue;
            double climate=t.climate(baseX+x,baseZ+z);
            if(biome==BIOME_DESERT||biome==BIOME_BEACH||biome==BIOME_HILLS
                    ||climate>0.34||y>=t.snowLine(baseX+x,baseZ+z))continue;
            int chance=biome==BIOME_FOREST?94:38;
            if((h&Long.MAX_VALUE)%100L>=chance)continue;
            if(biome==BIOME_FOREST){
                int gx=x-gladeX,gz=z-gladeZ;
                if(gx*gx+gz*gz<=gladeRadius*gladeRadius)continue;
            }
            boolean level=true;
            for(int dz=-2;dz<=2;dz++)for(int dx=-2;dx<=2;dx++){
                int px=x+dx,pz=z+dz;
                if(px<1||px>14||pz<1||pz>14||Math.abs(surfaceHeights[pz*16+px]-y)>2)
                    level=false;
                if(px>=0&&px<16&&pz>=0&&pz<16&&chunk.getBlockId(px,y+1,pz)!=AIR)
                    level=false;
            }
            if(level)placeSurfaceTree(chunk,x,y+1,z,h,hi);
        }

        // Young oak saplings make mature forests feel like living, regenerating woodland.
        // They are sparse, seed-stable and only placed on level, snow-free forest grass.
        long seedlingHash=decorationHash(baseX>>4,0,baseZ>>4,seed^0x5341504C494E4753L);
        int seedlings=1+(int)((seedlingHash>>>11)&1L);
        for(int n=0;n<seedlings;n++){
            long sh=decorationHash(baseX+n*47,3,baseZ-n*61,seed^0x594F554E47545245L);
            int sx=2+(int)((sh>>>8)&0x7fffffffL)%12;
            int sz=2+(int)((sh>>>24)&0x7fffffffL)%12;
            int sy=surfaceHeights[sz*16+sx];
            if(chunk.getBiomeId(sx,sz)!=BIOME_FOREST||chunk.getBlockId(sx,sy,sz)!=GRASS
                    ||chunk.getBlockId(sx,sy+1,sz)!=AIR||sy+2>=hi
                    ||t.climate(baseX+sx,baseZ+sz)>0.34
                    ||sy>=t.snowLine(baseX+sx,baseZ+sz)
                    ||(sh&Long.MAX_VALUE)%100L>=58L)continue;
            boolean level=true,nearTree=false;
            for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++){
                int px=sx+dx,pz=sz+dz;
                if(px<1||px>14||pz<1||pz>14
                        ||Math.abs(surfaceHeights[pz*16+px]-sy)>1)level=false;
                if(px>=0&&px<16&&pz>=0&&pz<16){
                    for(int yy=sy+1;yy<=sy+5&&yy<hi;yy++)
                        if(chunk.getBlockId(px,yy,pz)==B_LOG)nearTree=true;
                }
            }
            if(level&&!nearTree)chunk.setBlockId(sx,sy+1,sz,B_SAPLING);
        }
    }


    /** Small irregular leaf clusters add undergrowth while leaving ground cover walkable. */
    private void placeSurfaceBush(BaseFullChunk chunk,int x,int baseY,int z,long hash,int hi){
        int[][] leaves={{0,0,0},{1,0,0},{-1,0,0},{0,0,1},{0,0,-1},
                {0,1,0},{1,1,0},{-1,1,0},{0,1,1},{0,1,-1}};
        for(int i=0;i<leaves.length;i++){
            int[] p=leaves[i];
            if(i>0&&((hash>>>(i*3%48))&3L)==0L)continue;
            int px=x+p[0],py=baseY+p[1],pz=z+p[2];
            if(px<1||px>14||pz<1||pz>14||py>=hi)continue;
            if(chunk.getBlockId(px,py,pz)==AIR)chunk.setBlockId(px,py,pz,18);
        }
    }

    private void placeSurfaceTree(BaseFullChunk chunk,int x,int baseY,int z,long hash,int hi){
        // Three silhouettes: broad oak-like crowns, tall narrow crowns and
        // layered conifers. Shape is selected per tree for a less repetitive forest.
        int type=(int)((hash>>>18)&3L);
        int trunk=type==0?4+(int)((hash>>>12)&1L)
                :(type==1?6+(int)((hash>>>12)&1L):5+(int)((hash>>>12)&1L));
        if(baseY+trunk+4>=hi)return;
        for(int n=0;n<trunk;n++)if(chunk.getBlockId(x,baseY+n,z)!=AIR)return;
        for(int n=0;n<trunk;n++)chunk.setBlockId(x,baseY+n,z,B_LOG);
        int crownY=baseY+trunk-1;
        if(type==0){
            // Wide, rounded leafy crown.
            for(int layer=-2;layer<=1;layer++){
                int radius=layer==1?1:2;
                for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
                    if(Math.abs(dx)==radius&&Math.abs(dz)==radius
                            &&((hash+dx*13L+dz*7L)&3L)!=0L)continue;
                    placeLeafIfAir(chunk,x+dx,crownY+layer,z+dz,hi);
                }
            }
            placeLeafIfAir(chunk,x,crownY+2,z,hi);
            placeLeafIfAir(chunk,x-1,crownY+1,z,hi);
            placeLeafIfAir(chunk,x+1,crownY+1,z,hi);
        }else if(type==1){
            // Tall, compact crown with a slightly irregular top.
            for(int layer=-3;layer<=2;layer++){
                int radius=layer<=-2?1:(layer==2?0:2);
                for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
                    if(Math.abs(dx)==radius&&Math.abs(dz)==radius
                            &&((hash+dx*5L+dz*11L+layer)&1L)!=0L)continue;
                    placeLeafIfAir(chunk,x+dx,crownY+layer,z+dz,hi);
                }
            }
        }else if(type==2){
            // Tiered conifer profile: broad lower boughs taper toward the top.
            for(int layer=-4;layer<=2;layer++){
                int radius=layer<=-3?2:(layer<=0?1:0);
                if(layer==-1)radius=2;
                for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
                    if(Math.abs(dx)==radius&&Math.abs(dz)==radius
                            &&((hash+dx*17L+dz*3L+layer)&3L)==0L)continue;
                    placeLeafIfAir(chunk,x+dx,crownY+layer,z+dz,hi);
                }
            }
        }else{
            // Occasional mature broadleaf: a larger, layered crown creates
            // overlapping woodland canopies without making every tree identical.
            for(int layer=-2;layer<=2;layer++){
                int radius=layer==2?1:(layer== -2?2:3);
                for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
                    if(Math.abs(dx)==radius&&Math.abs(dz)==radius
                            &&((hash+dx*19L+dz*23L+layer)&3L)!=0L)continue;
                    placeLeafIfAir(chunk,x+dx,crownY+layer,z+dz,hi);
                }
            }
            placeLeafIfAir(chunk,x,crownY+3,z,hi);
        }
    }

    private void placeLeafIfAir(BaseFullChunk chunk,int x,int y,int z,int hi){
        if(x<1||x>14||z<1||z>14||y< -64||y>=hi)return;
        if(chunk.getBlockId(x,y,z)==AIR)chunk.setBlockId(x,y,z,18);
    }

    /**
     * Places Blender-exported blueprints deterministically. Blueprints are limited
     * to one chunk by the loader, so generation order can never leave half a build.
     */
    private void placeCustomBlueprints(BaseFullChunk chunk,long seed,int chunkX,int chunkZ,
            int[] surfaceHeights,int lo,int hi){
        for(StructureBlueprintRegistry.Blueprint blueprint:StructureBlueprintRegistry.all()){
            long salt=seed^0x3C6EF372FE94F82BL^blueprint.name.hashCode();
            long hash=decorationHash(chunkX,0,chunkZ,salt);
            if((hash&Long.MAX_VALUE)%900L!=0L)continue;
            int spanX=16-blueprint.sizeX,spanZ=16-blueprint.sizeZ;
            int x0=(int)((hash>>>8)&0x7fffffffL)%(spanX+1);
            int z0=(int)((hash>>>20)&0x7fffffffL)%(spanZ+1);
            int centerX=x0+blueprint.originX,centerZ=z0+blueprint.originZ;
            int surface=surfaceHeights[centerZ*16+centerX];
            int baseY=surface+1-blueprint.originY;
            if(baseY<lo+1||baseY+blueprint.sizeY>=hi)continue;

            boolean valid=true;
            for(int z=z0;z<z0+blueprint.sizeZ&&valid;z++)for(int x=x0;x<x0+blueprint.sizeX;x++){
                int columnSurface=surfaceHeights[z*16+x];
                if(Math.abs(columnSurface-surface)>2||chunk.getBlockId(x,baseY-1,z)==AIR
                        ||chunk.getBlockId(x,baseY-1,z)==STILL_WATER){valid=false;break;}
                for(int y=baseY;y<baseY+blueprint.sizeY;y++){
                    if(chunk.getBlockId(x,y,z)!=AIR){valid=false;break;}
                }
                if(!valid)break;
            }
            if(!valid)continue;
            for(StructureBlueprintRegistry.Block block:blueprint.blocks){
                chunk.setBlockId(x0+block.x,baseY+block.y,z0+block.z,block.id);
            }
            LOG.info("Placed custom blueprint '"+blueprint.name+"' in chunk "+chunkX+","+chunkZ);
        }
    }

    private void carveCaves(BaseFullChunk chunk,NexoraTerrain t,int baseX,int baseZ,int[] surfaceHeights,int lo){
        for(int z=0;z<16;z++)for(int x=0;x<16;x++){
            int wx=baseX+x,wz=baseZ+z;
            int target=surfaceHeights[z*16+x];
            double dx=wx-64.0,dz=wz-64.0;
            if(dx*dx+dz*dz<110.0*110.0)continue;
            int bottom=Math.max(lo+5,6),top=target-6;
            for(int y=bottom;y<top;y++){
                if(!t.isCave(wx,y,wz))continue;
                int id=chunk.getBlockId(x,y,z);
                if(id==STONE||id==DIRT||id==GRASS||id==B_SAND||id==B_GRAVEL||id==B_CLAY){
                    chunk.setBlockId(x,y,z,(t.isUndergroundLake(wx,y,wz)||t.isUndergroundWaterfall(wx,y,wz))?STILL_WATER:AIR);
                }
            }
        }
    }

    /**
     * Places rare, fully chunk-contained underground structures. A solid roof and
     * floor are required so structures do not open caves to the surface or float.
     */
    private void generateUndergroundStructure(BaseFullChunk chunk,long seed,int chunkX,int chunkZ,
            int[] surfaceHeights,int lo,int hi){
        long hash=decorationHash(chunkX,0,chunkZ,seed^0x6A09E667F3BCC909L);
        int roll=(int)((hash&Long.MAX_VALUE)%240L);
        int type=roll==0?1:(roll<=2?2:(roll<=7?3:0));
        if(type==0)return;
        int y=22+(int)((hash>>>9)&15L);
        int minX=type==1?1:(type==2?4:2),maxX=type==1?14:(type==2?11:13);
        int minZ=type==1?1:(type==3?5:(type==2?4:2)),maxZ=type==1?14:(type==3?10:(type==2?11:13));
        if(y<lo+10||y+7>=hi)return;
        double dx=(chunkX<<4)+8-64.0,dz=(chunkZ<<4)+8-64.0;
        if(dx*dx+dz*dz<110.0*110.0)return;
        for(int z=minZ;z<=maxZ;z++)for(int x=minX;x<=maxX;x++){
            if(surfaceHeights[z*16+x]<y+9)return;
            if(chunk.getBlockId(x,y-1,z)!=STONE||chunk.getBlockId(x,y+6,z)!=STONE)return;
        }
        if(type==1)buildUndergroundVillage(chunk,minX,maxX,minZ,maxZ,y);
        else if(type==2)buildAncientShrine(chunk,minX,maxX,minZ,maxZ,y);
        else buildAbandonedMine(chunk,minX,maxX,minZ,maxZ,y);
        createStructureChests(chunk,chunkX,chunkZ,minX,maxX,minZ,maxZ,y,type,seed);
        connectStructureToNearbyCave(chunk,minX,maxX,minZ,maxZ,y,surfaceHeights,lo,hi);
    }

    /** Creates usable chests and fills every one with seed-stable structure loot. */
    private void createStructureChests(BaseFullChunk chunk,int chunkX,int chunkZ,
            int minX,int maxX,int minZ,int maxZ,int y,int structureType,long worldSeed){
        for(int z=minZ;z<=maxZ;z++)for(int x=minX;x<=maxX;x++){
            if(chunk.getBlockId(x,y+1,z)!=B_CHEST)continue;
            Vector3 position=new Vector3((chunkX<<4)+x,y+1,(chunkZ<<4)+z);
            BlockEntity blockEntity=BlockEntity.createBlockEntity(BlockEntity.CHEST,chunk,
                    BlockEntity.getDefaultCompound(position,BlockEntity.CHEST));
            if(blockEntity instanceof BlockEntityChest chest){
                fillStructureLoot(chest,structureType,
                        decorationHash((chunkX<<4)+x,y+1,(chunkZ<<4)+z,worldSeed^0x4C4F4F545F4E4558L));
            }else{
                LOG.warning("Could not create usable structure chest at "+position);
            }
        }
    }

    /**
     * Each chest gets a compact, deterministic loot roll. Village supplies are
     * modest, the shrine is valuable, and abandoned-mine caches focus on mining gear.
     */
    private void fillStructureLoot(BlockEntityChest chest,int structureType,long lootSeed){
        java.util.Random random=new java.util.Random(lootSeed);
        int stacks=5+random.nextInt(4);
        for(int slot=0;slot<stacks;slot++){
            int roll=random.nextInt(100),id,count,meta=0;
            if(structureType==1){
                if(roll<24){id=297;count=2+random.nextInt(5);}              // bread
                else if(roll<43){id=296;count=4+random.nextInt(9);}         // wheat
                else if(roll<58){id=295;count=3+random.nextInt(8);}         // seeds
                else if(roll<74){id=263;count=2+random.nextInt(5);}         // coal
                else if(roll<88){id=39+random.nextInt(2);count=1+random.nextInt(4);} // mushrooms
                else if(roll<97){id=265;count=1+random.nextInt(3);}         // iron
                else{id=388;count=1;}                                      // rare emerald
            }else if(structureType==2){
                if(roll<22){id=266;count=2+random.nextInt(5);}              // gold
                else if(roll<42){id=265;count=2+random.nextInt(5);}         // iron
                else if(roll<58){id=351;meta=4;count=4+random.nextInt(9);}  // lapis
                else if(roll<73){id=331;count=3+random.nextInt(9);}         // redstone
                else if(roll<86){id=264;count=1+random.nextInt(2);}         // diamond
                else if(roll<96){id=388;count=1+random.nextInt(2);}         // emerald
                else{id=322;count=1;}                                      // golden apple
            }else{
                if(roll<25){id=263;count=4+random.nextInt(9);}              // coal
                else if(roll<45){id=265;count=2+random.nextInt(5);}         // iron
                else if(roll<60){id=66;count=4+random.nextInt(9);}          // rails
                else if(roll<75){id=50;count=4+random.nextInt(9);}          // torches
                else if(roll<87){id=331;count=3+random.nextInt(7);}         // redstone
                else if(roll<96){id=257;count=1;}                          // iron pickaxe
                else{id=266;count=1+random.nextInt(2);}                     // gold
            }
            chest.getInventory().addItem(Item.get(id,meta,count));
        }
    }

    /**
     * Expanded underground village: four larger homes, four market stalls,
     * a central fountain, paved square, crop beds, gardens and lanterns.
     * The whole settlement stays inside one chunk for safe deterministic generation.
     */
    /**
     * A coherent underground settlement: four compact cottages face the plaza,
     * two market rows sit outside the main lanes, and enclosed farms fill the
     * side courtyards. All pieces remain inside the chunk-owned 14x14 footprint.
     */
    private void buildUndergroundVillage(BaseFullChunk chunk,int minX,int maxX,int minZ,int maxZ,int y){
        for(int z=minZ;z<=maxZ;z++)for(int x=minX;x<=maxX;x++){
            boolean border=x==minX||x==maxX||z==minZ||z==maxZ;
            chunk.setBlockId(x,y,z,border?B_MOSSY_COBBLESTONE:
                    (((x+z)%9==0)?B_MOSSY_COBBLESTONE:B_STONE_BRICKS));
            for(int h=1;h<=6;h++)chunk.setBlockId(x,y+h,z,AIR);
        }

        // Four homes with doors facing inward toward the shared square.
        buildVillageHouse(chunk,1,1,y,0);
        buildVillageHouse(chunk,10,1,y,1);
        buildVillageHouse(chunk,1,10,y,2);
        buildVillageHouse(chunk,10,10,y,3);

        // Covered market booths occupy the middle of each outer side.
        buildVillageStall(chunk,6,1,y,0);
        buildVillageStall(chunk,6,12,y,1);

        // Two enclosed growing plots, with irrigation channels and crop rows.
        buildVillageFarm(chunk,1,6,y);
        buildVillageFarm(chunk,11,6,y);

        // Paved cross-shaped lanes and a broad central gathering square.
        for(int n=5;n<=10;n++)for(int z=5;z<=10;z++){
            int id=((n+z)%7==0)?B_MOSSY_COBBLESTONE:B_COBBLESTONE;
            chunk.setBlockId(n,y,z,id);
        }
        for(int n=5;n<=9;n++){
            chunk.setBlockId(n,y,4,B_COBBLESTONE);
            chunk.setBlockId(n,y,11,B_COBBLESTONE);
        }
        // Short paths connect every cottage and both farm gates to the plaza.
        for(int x=2;x<=6;x++)chunk.setBlockId(x,y,5,B_COBBLESTONE);
        for(int z=2;z<=6;z++)chunk.setBlockId(9,y,z,B_COBBLESTONE);
        for(int z=8;z<=9;z++)chunk.setBlockId(10,y,z,B_COBBLESTONE);
        // Open two-block-wide gates on the inner sides of the fenced farms.
        for(int z=7;z<=8;z++){
            chunk.setBlockId(4,y,z,AIR);
            chunk.setBlockId(11,y,z,AIR);
        }

        // Layered fountain, with a shallow pool, rim and illuminated center.
        // A real 2x2 water basin: keep every source block intact instead of
        // replacing the pool with glowstone. The raised spout sits above it.
        for(int x=7;x<=8;x++)for(int z=7;z<=8;z++){
            chunk.setBlockId(x,y,z,B_STONE_BRICKS);
            chunk.setBlockId(x,y+1,z,STILL_WATER);
        }
        for(int[] p:new int[][]{{6,7},{6,8},{9,7},{9,8},{7,6},{8,6},{7,9},{8,9}})
            chunk.setBlockId(p[0],y,p[1],B_MOSSY_COBBLESTONE);
        chunk.setBlockId(7,y+2,7,B_GLOWSTONE);
        chunk.setBlockId(7,y+3,7,B_STONE_BRICKS);
        chunk.setBlockId(8,y+2,8,B_SLAB);

        // Four tall plaza lamps and smaller lights at the market entrances.
        for(int[] p:new int[][]{{5,5},{10,5},{5,10},{10,10}}){
            chunk.setBlockId(p[0],y+1,p[1],B_FENCE);
            chunk.setBlockId(p[0],y+2,p[1],B_IRON_BARS);
            chunk.setBlockId(p[0],y+3,p[1],B_GLOWSTONE);
        }
        for(int[] p:new int[][]{{7,4},{8,4},{7,11},{8,11},{4,7},{11,8}}){
            chunk.setBlockId(p[0],y+1,p[1],B_FENCE);
            chunk.setBlockId(p[0],y+2,p[1],B_GLOWSTONE);
        }

        // Seating, flower beds and mushroom patches soften the stone layout.
        for(int[] p:new int[][]{{6,6},{9,6},{6,9},{9,9}}){
            chunk.setBlockId(p[0],y+1,p[1],B_SLAB);
            chunk.setBlockId(p[0],y,p[1],B_PLANKS);
        }
        for(int[] p:new int[][]{{5,7},{5,8},{10,7},{10,8},{7,5},{8,5},{7,10},{8,10}}){
            chunk.setBlockId(p[0],y,p[1],B_MYCELIUM);
            chunk.setBlockId(p[0],y+1,p[1],(p[0]+p[1])%2==0?37:38);
        }
        // Four pocket gardens occupy the free strips between homes and market booths.
        for(int[] p:new int[][]{{5,2},{9,2},{5,13},{9,13}}){
            chunk.setBlockId(p[0],y,p[1],B_MYCELIUM);
            chunk.setBlockId(p[0],y+1,p[1],(p[0]+p[1])%2==0?B_BROWN_MUSHROOM:B_RED_MUSHROOM);
            chunk.setBlockId(p[0],y+1,p[1]+(p[1]<8?1:-1),37);
        }
        // Low stone edging and glow accents make each garden readable underground.
        for(int[] p:new int[][]{{5,1},{9,1},{5,14},{9,14}}){
            chunk.setBlockId(p[0],y,p[1],B_MOSSY_COBBLESTONE);
            chunk.setBlockId(p[0],y+1,p[1],B_GLOWSTONE);
        }

        // Cave-edge buttresses frame the settlement without taking space from homes,
        // farms, market stalls or the southern entrance.
        int[][] supports={{0,5},{0,10},{15,5},{15,10},{5,0},{10,0},{5,15},{10,15}};
        for(int[] p:supports){
            int sx=p[0],sz=p[1];
            chunk.setBlockId(sx,y,sz,B_MOSSY_COBBLESTONE);
            chunk.setBlockId(sx,y+1,sz,B_COBBLESTONE);
            chunk.setBlockId(sx,y+2,sz,B_MOSSY_COBBLESTONE);
            chunk.setBlockId(sx,y+3,sz,B_GLOWSTONE);
            chunk.setBlockId(sx,y+4,sz,B_STONE_BRICKS);
            // A short ceiling collar makes each support feel anchored into the cavern.
            chunk.setBlockId(sx,y+5,sz,B_MOSSY_COBBLESTONE);
        }

        // A clearly marked arched gateway at the south side of the settlement.
        for(int x=6;x<=9;x++){
            chunk.setBlockId(x,y+4,14,B_STONE_BRICKS);
            chunk.setBlockId(x,y+5,14,B_STONE_BRICKS);
        }
        for(int x:new int[]{6,9}){
            chunk.setBlockId(x,y+1,14,B_LOG);
            chunk.setBlockId(x,y+2,14,B_LOG);
            chunk.setBlockId(x,y+3,14,B_LOG);
        }
        chunk.setBlockId(7,y+4,14,B_GLOWSTONE);
        chunk.setBlockId(8,y+4,14,B_GLOWSTONE);

        // A short paved approach continues through the gate to the chunk edge.
        for(int z=14;z<=15;z++)for(int x=7;x<=8;x++)
            chunk.setBlockId(x,y,z,(z==15)?B_MOSSY_COBBLESTONE:B_COBBLESTONE);
        // Paired entrance lanterns frame the gateway without narrowing its opening.
        for(int x:new int[]{5,10}){
            chunk.setBlockId(x,y,14,B_STONE_BRICKS);
            chunk.setBlockId(x,y+1,14,B_FENCE);
            chunk.setBlockId(x,y+2,14,B_GLOWSTONE);
            chunk.setBlockId(x,y+3,14,B_SLAB);
        }
    }

    /** A 4x4 timber cottage with a stone plinth, clear entrance and chimney. */
    private void buildVillageHouse(BaseFullChunk chunk,int x1,int z1,int y,int facing){
        int doorX=x1+1,doorZ=z1+1;
        for(int x=x1;x<x1+4;x++)for(int z=z1;z<z1+4;z++){
            boolean edge=x==x1||x==x1+3||z==z1||z==z1+3;
            chunk.setBlockId(x,y,z,edge?B_MOSSY_COBBLESTONE:B_PLANKS);
            for(int h=1;h<=3;h++){
                boolean doorway=(facing==0&&z==z1+3&&x==doorX)
                        ||(facing==1&&x==x1&&z==doorZ)
                        ||(facing==2&&x==x1+3&&z==doorZ)
                        ||(facing==3&&z==z1&&x==doorX);
                if(!edge||doorway){chunk.setBlockId(x,y+h,z,AIR);continue;}
                boolean corner=(x==x1||x==x1+3)&&(z==z1||z==z1+3);
                int wall=corner?B_LOG:(h==1?B_STONE_BRICKS:B_PLANKS);
                if(h==2&&!corner)wall=B_GLASS;
                chunk.setBlockId(x,y+h,z,wall);
            }
        }

        // Open doorway avoids legacy door metadata differences between Nukkit forks.

        // Four roof silhouettes: alternating ridge direction and material accents.
        int roof=(facing==0)?B_PLANKS:(facing==1?B_COBBLESTONE:(facing==2?B_MOSSY_COBBLESTONE:B_LOG));
        for(int x=x1-1;x<=x1+4;x++){
            chunk.setBlockId(x,y+4,z1-1,B_STAIRS);
            chunk.setBlockId(x,y+4,z1+4,B_STAIRS);
        }
        for(int z=z1;z<z1+4;z++){
            chunk.setBlockId(x1-1,y+4,z, B_STAIRS);
            chunk.setBlockId(x1+4,y+4,z, B_STAIRS);
        }
        // Raised roof shoulders make the cottages visibly pitched instead of flat.
        if((facing&1)==0){
            for(int x=x1;x<x1+4;x++){
                chunk.setBlockId(x,y+5,z1,roof);
                chunk.setBlockId(x,y+5,z1+3,roof);
            }
            for(int x=x1+1;x<=x1+2;x++)chunk.setBlockId(x,y+6,z1+1,B_SLAB);
            for(int x=x1+1;x<=x1+2;x++)chunk.setBlockId(x,y+6,z1+2,B_SLAB);
        }else{
            for(int z=z1;z<z1+4;z++){
                chunk.setBlockId(x1,y+5,z,roof);
                chunk.setBlockId(x1+3,y+5,z,roof);
            }
            for(int z=z1+1;z<=z1+2;z++)chunk.setBlockId(x1+1,y+6,z,B_SLAB);
            for(int z=z1+1;z<=z1+2;z++)chunk.setBlockId(x1+2,y+6,z,B_SLAB);
        }
        for(int x=x1;x<x1+4;x++)for(int z=z1;z<z1+4;z++)
            if(chunk.getBlockId(x,y+4,z)==AIR)chunk.setBlockId(x,y+4,z,roof);

        // Chimney with a dark opening and a small stone cap.
        int chimneyX=x1+3,chimneyZ=z1+1;
        chunk.setBlockId(chimneyX,y+4,chimneyZ,B_STONE_BRICKS);
        chunk.setBlockId(chimneyX,y+5,chimneyZ,B_COBBLESTONE);
        chunk.setBlockId(chimneyX,y+6,chimneyZ,B_MOSSY_COBBLESTONE);

        // Each cottage has a distinct, non-overlapping interior layout.
        // Clear the four furnishing cells first so roof/wall details cannot trap items.
        for(int ix=1;ix<=2;ix++)for(int iz=1;iz<=2;iz++){
            chunk.setBlockId(x1+ix,y+1,z1+iz,AIR);
            chunk.setBlockId(x1+ix,y+2,z1+iz,AIR);
        }
        chunk.setBlockId(x1+1,y+3,z1+1,B_GLOWSTONE);
        if(facing==0){
            chunk.setBlockId(x1+1,y+1,z1+1,B_CHEST);
            chunk.setBlockId(x1+2,y+1,z1+1,B_CRAFTING);
            chunk.setBlockId(x1+1,y+1,z1+2,B_FURNACE);
            chunk.setBlockId(x1+2,y+1,z1+2,B_BOOKSHELF);
        }else if(facing==1){
            // A two-block wool sleeping nook is safe on legacy servers where
            // single-block bed placement would create an invalid bed entity.
            chunk.setBlockId(x1+1,y+1,z1+1,35);
            chunk.setBlockId(x1+1,y+1,z1+2,35);
            chunk.setBlockId(x1+2,y+1,z1+1,B_BOOKSHELF);
            chunk.setBlockId(x1+2,y+1,z1+2,B_CHEST);
        }else if(facing==2){
            chunk.setBlockId(x1+1,y+1,z1+1,B_BOOKSHELF);
            chunk.setBlockId(x1+2,y+1,z1+1,B_BOOKSHELF);
            chunk.setBlockId(x1+1,y+1,z1+2,B_CHEST);
            chunk.setBlockId(x1+2,y+1,z1+2,B_CRAFTING);
        }else{
            chunk.setBlockId(x1+1,y+1,z1+1,B_BROWN_MUSHROOM);
            chunk.setBlockId(x1+2,y+1,z1+1,B_RED_MUSHROOM);
            chunk.setBlockId(x1+1,y+1,z1+2,B_CHEST);
            chunk.setBlockId(x1+2,y+1,z1+2,B_FURNACE);
        }
        // A narrow colored runner stays on the floor and never covers furniture.
        for(int n=0;n<2;n++)chunk.setBlockId(x1+1+n,y,z1+2,35);

        // Small entrance step and a pair of flower pots represented by flowers.
        int sx=facing==1?x1-1:(facing==2?x1+4:doorX);
        int sz=facing==0?z1+4:(facing==3?z1-1:doorZ);
        if(sx>=1&&sx<=14&&sz>=1&&sz<=14){
            chunk.setBlockId(sx,y,sz,B_MOSSY_COBBLESTONE);
            // Put the flower beside the step, never in the doorway itself.
            int flowerX=sx+(facing==0||facing==3?1:0);
            int flowerZ=sz+(facing==1||facing==2?1:0);
            if(flowerX>=1&&flowerX<=14&&flowerZ>=1&&flowerZ<=14)
                chunk.setBlockId(flowerX,y+1,flowerZ,37);
        }
    }

    /** Detailed 3x3 market booth with a striped canopy, counter, stock and lantern. */
    private void buildVillageStall(BaseFullChunk chunk,int x1,int z1,int y,int stall){
        for(int x=x1;x<x1+3;x++)for(int z=z1;z<z1+3;z++){
            chunk.setBlockId(x,y,z,B_PLANKS);
            for(int h=1;h<=2;h++)chunk.setBlockId(x,y+h,z,AIR);
        }
        for(int[] p:new int[][]{{x1,z1},{x1+2,z1},{x1,z1+2},{x1+2,z1+2}})
            for(int h=1;h<=2;h++)chunk.setBlockId(p[0],y+h,p[1],B_FENCE);
        // Deep overhanging awning with a contrasting front edge.
        for(int x=x1-1;x<=x1+3;x++)for(int z=z1-1;z<=z1+3;z++){
            if(x<1||x>14||z<1||z>14)continue;
            int canopy=(z==z1-1||z==z1+3)?((x+stall)%2==0?35:B_PLANKS):B_PLANKS;
            chunk.setBlockId(x,y+3,z,canopy);
        }
        // A chest faces the plaza through an intentionally open serving side.
        // The rear counter is opposite the plaza-facing side for each booth.
        chunk.setBlockId(x1+1,y+1,z1+1,B_CHEST);
        int rearZ=z1+(stall==0?0:2);
        chunk.setBlockId(x1+1,y+1,rearZ,B_COBBLESTONE);
        chunk.setBlockId(x1+1,y+2,z1+1,B_GLOWSTONE);
        // Produce displays sit on the side posts, leaving the chest reachable.
        chunk.setBlockId(x1,y+1,z1+1,stall==0?37:B_BROWN_MUSHROOM);
        chunk.setBlockId(x1+2,y+1,z1+1,stall==0?38:B_RED_MUSHROOM);
        chunk.setBlockId(x1,y+2,z1+1,B_SLAB);
        chunk.setBlockId(x1+2,y+2,z1+1,B_SLAB);
    }

    /** Two 4x4 irrigated garden plots with fenced borders and alternating crop rows. */
    private void buildVillageFarm(BaseFullChunk chunk,int x1,int z1,int y){
        for(int x=x1;x<x1+4;x++)for(int z=z1;z<z1+4;z++){
            boolean edge=x==x1||x==x1+3||z==z1||z==z1+3;
            chunk.setBlockId(x,y,z,edge?B_FENCE:B_FARMLAND);
            if(edge)continue;
            if((x+z)%3==0)chunk.setBlockId(x,y+1,z,B_WHEAT);
            else if((x+z)%3==1)chunk.setBlockId(x,y+1,z,37);
        }
        chunk.setBlockId(x1+1,y+1,z1+1,STILL_WATER);
        chunk.setBlockId(x1+2,y+1,z1+2,STILL_WATER);
    }

    /** A compact buried shrine with pillars, an altar and a lit central chamber. */
    private void buildAncientShrine(BaseFullChunk chunk,int minX,int maxX,int minZ,int maxZ,int y){
        for(int z=minZ;z<=maxZ;z++)for(int x=minX;x<=maxX;x++){
            chunk.setBlockId(x,y,z,B_MOSSY_COBBLESTONE);
            chunk.setBlockId(x,y+5,z,B_STONE_BRICKS);
            boolean edge=x==minX||x==maxX||z==minZ||z==maxZ;
            for(int h=1;h<=4;h++)chunk.setBlockId(x,y+h,z,edge?B_STONE_BRICKS:AIR);
        }
        int[][] pillars={{5,5},{10,5},{5,10},{10,10}};
        for(int[] p:pillars){
            for(int h=1;h<=4;h++)chunk.setBlockId(p[0],y+h,p[1],B_COBBLESTONE);
            chunk.setBlockId(p[0],y+4,p[1],B_GLOWSTONE);
        }
        // Raised altar, ring of cracked-looking mossy blocks and relic display.
        for(int x=7;x<=9;x++)for(int z=7;z<=9;z++)
            chunk.setBlockId(x,y,z,(x==8&&z==8)?B_GLOWSTONE:B_MOSSY_COBBLESTONE);
        chunk.setBlockId(8,y+1,8,B_STONE_BRICKS);
        chunk.setBlockId(8,y+2,8,B_GLOWSTONE);
        chunk.setBlockId(8,y+3,8,B_QUARTZ);
        for(int x=5;x<=10;x+=5){
            chunk.setBlockId(x,y+1,8,B_CHEST);
            chunk.setBlockId(x,y+2,8,B_TORCH);
        }
        chunk.setBlockId(8,y+4,5,B_TORCH);
        chunk.setBlockId(8,y+4,10,B_TORCH);
        // A barred relic alcove and fractured-looking side details.
        for(int h=1;h<=3;h++){
            chunk.setBlockId(6,y+h,8,B_IRON_BARS);
            chunk.setBlockId(10,y+h,8,B_IRON_BARS);
        }
        chunk.setBlockId(5,y+1,8,B_MOSSY_COBBLESTONE);
        chunk.setBlockId(11,y+1,8,B_MOSSY_COBBLESTONE);
        chunk.setBlockId(5,y+2,8,B_QUARTZ);
        chunk.setBlockId(11,y+2,8,B_QUARTZ);
        chunk.setBlockId(6,y+4,6,B_COBWEB);
        chunk.setBlockId(10,y+4,10,B_COBWEB);
        // A patterned ceremonial floor leads to a raised, gilded altar.
        for(int x=6;x<=10;x++)for(int z=6;z<=10;z++){
            if((x+z)%2==0&&(x==6||x==10||z==6||z==10))
                chunk.setBlockId(x,y,z,B_LAPIS_BLOCK);
        }
        chunk.setBlockId(8,y+1,7,B_GOLD_BLOCK);
        chunk.setBlockId(8,y+1,9,B_GOLD_BLOCK);
        chunk.setBlockId(7,y+1,8,B_GOLD_BLOCK);
        chunk.setBlockId(9,y+1,8,B_GOLD_BLOCK);
        // Two recessed reliquary niches with obsidian frames.
        for(int h=1;h<=3;h++){
            chunk.setBlockId(4,y+h,7,B_OBSIDIAN);
            chunk.setBlockId(4,y+h,9,B_OBSIDIAN);
            chunk.setBlockId(11,y+h,7,B_OBSIDIAN);
            chunk.setBlockId(11,y+h,9,B_OBSIDIAN);
        }
        chunk.setBlockId(4,y+2,8,B_GLOWSTONE);
        chunk.setBlockId(11,y+2,8,B_GLOWSTONE);
        // Stone stair approach to the altar.
        chunk.setBlockId(8,y+1,6,B_STAIRS);
        chunk.setBlockId(8,y+1,10,B_STAIRS);
    }

    /** A short abandoned mine with timber frames and a central rail line. */
    private void buildAbandonedMine(BaseFullChunk chunk,int minX,int maxX,int minZ,int maxZ,int y){
        for(int z=minZ;z<=maxZ;z++)for(int x=minX;x<=maxX;x++){
            chunk.setBlockId(x,y,z,B_COBBLESTONE);
            chunk.setBlockId(x,y+4,z,B_STONE_BRICKS);
            boolean side=z==minZ||z==maxZ;
            for(int h=1;h<=3;h++)chunk.setBlockId(x,y+h,z,side?B_STONE_BRICKS:AIR);
        }
        for(int x=minX+1;x<maxX;x++){
            if((x-minX)%4==1){
                chunk.setBlockId(x,y+1,minZ+1,B_LOG);
                chunk.setBlockId(x,y+1,maxZ-1,B_LOG);
                chunk.setBlockId(x,y+3,minZ+1,B_LOG);
                chunk.setBlockId(x,y+3,maxZ-1,B_LOG);
                for(int z=minZ+1;z<maxZ;z++)chunk.setBlockId(x,y+3,z,B_PLANKS);
            }
            chunk.setBlockId(x,y+1,8,B_RAIL);
        }
        // Side alcoves, supply crates and a small collapsed section.
        for(int z=minZ+1;z<maxZ;z++){
            if(z%3==0){
                chunk.setBlockId(4,y+1,z,B_CHEST);
                chunk.setBlockId(11,y+1,z,B_FURNACE);
            }
        }
        for(int x=5;x<=6;x++)for(int z=7;z<=8;z++)chunk.setBlockId(x,y+1,z,B_GRAVEL);
        // Cobwebs and a broken support frame sell the abandoned look.
        chunk.setBlockId(5,y+3,6,B_COBWEB);
        chunk.setBlockId(10,y+3,9,B_COBWEB);
        chunk.setBlockId(8,y+2,5,B_COBWEB);
        chunk.setBlockId(7,y+1,9,B_CHEST);
        chunk.setBlockId(9,y+1,9,B_FURNACE);
        chunk.setBlockId(3,y+2,7,B_TORCH);
        chunk.setBlockId(12,y+2,7,B_TORCH);
        // Two widened side chambers branch from the rail tunnel.
        for(int cx:new int[]{6,10}){
            for(int z=6;z<=9;z++){
                for(int h=1;h<=3;h++)chunk.setBlockId(cx,y+h,z,AIR);
                chunk.setBlockId(cx,y,z,B_COBBLESTONE);
            }
            chunk.setBlockId(cx,y+1,6,B_CHEST);
            chunk.setBlockId(cx,y+1,9,B_CHEST);
            chunk.setBlockId(cx,y+3,7,B_GLOWSTONE);
        }
        // A reinforced loading platform and a marked junction.
        for(int z=6;z<=9;z++){
            chunk.setBlockId(8,y,z,B_PLANKS);
            chunk.setBlockId(8,y+1,z,B_RAIL);
        }
        chunk.setBlockId(8,y+2,6,B_LADDER);
        chunk.setBlockId(8,y+2,9,B_LADDER);
        chunk.setBlockId(5,y+1,6,B_GOLD_BLOCK);
        chunk.setBlockId(11,y+1,9,B_GOLD_BLOCK);
    }

    /**
     * Opens a short, supported access tunnel only when it reaches an existing cave.
     * This keeps structures discoverable without creating a shaft to the surface.
     */
    private void connectStructureToNearbyCave(BaseFullChunk chunk,int minX,int maxX,int minZ,int maxZ,
            int y,int[] surfaceHeights,int lo,int hi){
        int midX=(minX+maxX)/2,midZ=(minZ+maxZ)/2;
        int[][] dirs={{0,-1},{1,0},{0,1},{-1,0}};
        int bestDir=-1,bestDistance=Integer.MAX_VALUE,bestY=y;
        for(int d=0;d<dirs.length;d++){
            int dx=dirs[d][0],dz=dirs[d][1];
            int start=dx<0?minX-1:(dx>0?maxX+1:midX);
            int startZ=dz<0?minZ-1:(dz>0?maxZ+1:midZ);
            for(int distance=1;distance<=7;distance++){
                int x=start+dx*(distance-1),z=startZ+dz*(distance-1);
                if(x<1||x>14||z<1||z>14)break;
                boolean open=true;
                for(int h=1;h<=3;h++)if(chunk.getBlockId(x,y+h,z)!=AIR)open=false;
                if(open&&surfaceHeights[z*16+x]>=y+9&&distance<bestDistance){
                    bestDir=d;bestDistance=distance;bestY=y;
                    break;
                }
            }
        }
        if(bestDir<0)return;
        int dx=dirs[bestDir][0],dz=dirs[bestDir][1];
        int x=dx<0?minX-1:(dx>0?maxX+1:midX);
        int z=dz<0?minZ-1:(dz>0?maxZ+1:midZ);
        // Open a doorway in the structure wall and continue to the nearby cave pocket.
        int wallX=dx<0?minX:(dx>0?maxX:midX);
        int wallZ=dz<0?minZ:(dz>0?maxZ:midZ);
        for(int h=1;h<=3;h++)chunk.setBlockId(wallX,y+h,wallZ,AIR);
        for(int step=0;step<bestDistance;step++){
            int tx=x+dx*step,tz=z+dz*step;
            if(tx<1||tx>14||tz<1||tz>14)break;
            if(surfaceHeights[tz*16+tx]<bestY+9)break;
            chunk.setBlockId(tx,y, tz,B_COBBLESTONE);
            for(int h=1;h<=3;h++)chunk.setBlockId(tx,y+h,tz,AIR);
            chunk.setBlockId(tx,y+4,tz,B_STONE_BRICKS);
            if(step%3==1)chunk.setBlockId(tx,y+3,tz,B_TORCH);
        }
    }

    /** Adds sparse, seed-stable stone formations only inside already-open cave air. */
    private void decorateCaves(BaseFullChunk chunk,int baseX,int baseZ,int[] surfaceHeights,int lo){
        for(int z=0;z<16;z++)for(int x=0;x<16;x++){
            int wx=baseX+x,wz=baseZ+z,target=surfaceHeights[z*16+x];
            double dx=wx-64.0,dz=wz-64.0;
            if(dx*dx+dz*dz<110.0*110.0)continue;
            int bottom=Math.max(lo+9,13),top=target-7,floorFormationUntil=bottom-1;
            for(int y=bottom;y<top;y++){
                if(chunk.getBlockId(x,y,z)!=AIR)continue;
                int above=chunk.getBlockId(x,y+1,z),below=chunk.getBlockId(x,y-1,z);
                long ceilingHash=decorationHash(wx,y,wz,0x51A7L);
                long floorHash=decorationHash(wx,y,wz,0x7B31L);
                int caveBiome=terrainBiome(wx,y,wz);
                // Rare, seed-stable feature anchors create larger cave set pieces.
                if(caveBiome==1&&below==STONE&&(floorHash&Long.MAX_VALUE)%1800L<3L)
                    decorateFungalPatch(chunk,x,y,z,floorHash);
                if(caveBiome==2&&below==STONE&&(floorHash&Long.MAX_VALUE)%2200L<3L)
                    decorateCrystalCluster(chunk,x,y,z,floorHash,top);
                if(caveBiome==1&&below==STONE&&(floorHash&Long.MAX_VALUE)%1000L<95L){
                    chunk.setBlockId(x,y-1,z,B_MYCELIUM);
                    if((floorHash>>>9&0x7FFL)==17L)chunk.setBlockId(x,y,z,((floorHash>>>22)&1L)==0?B_BROWN_MUSHROOM:B_RED_MUSHROOM);
                }else if(caveBiome==2){
                    if(below==STONE&&(floorHash&Long.MAX_VALUE)%1000L<24L)
                        chunk.setBlockId(x,y-1,z,(floorHash&31L)==0?B_GLOWSTONE:B_QUARTZ);
                    else if(above==STONE&&(ceilingHash&Long.MAX_VALUE)%1000L<18L)
                        chunk.setBlockId(x,y+1,z,(ceilingHash&63L)==0?B_GLOWSTONE:B_QUARTZ);
                }
                // Grand stone halls get occasional monumental formations, not just
                // the short teeth used in ordinary tunnels. Keep them sparse and
                // fully inside existing cave air so they never punch new holes.
                if(caveBiome==3&&below==STONE&&(floorHash&Long.MAX_VALUE)%4200L==0L){
                    int length=4+(int)((floorHash>>>14)&7L);
                    boolean clear=true;
                    for(int n=0;n<length&&y+n<top;n++)
                        if(chunk.getBlockId(x,y+n,z)!=AIR){clear=false;break;}
                    if(clear){
                        for(int n=0;n<length;n++)
                            chunk.setBlockId(x,y+n,z,n==length-1?B_MOSSY_COBBLESTONE:STONE);
                        continue;
                    }
                }
                if(caveBiome==3&&above==STONE&&(ceilingHash&Long.MAX_VALUE)%5200L==0L){
                    int length=4+(int)((ceilingHash>>>14)&7L);
                    boolean clear=true;
                    for(int n=0;n<length&&y-n>=bottom;n++)
                        if(chunk.getBlockId(x,y-n,z)!=AIR){clear=false;break;}
                    if(clear){
                        for(int n=0;n<length;n++)
                            chunk.setBlockId(x,y-n,z,n==length-1?B_MOSSY_COBBLESTONE:STONE);
                        continue;
                    }
                }
                int ceilingChance=caveBiome==3?24:13;
                int floorChance=caveBiome==3?20:10;
                if(above==STONE&&(ceilingHash&Long.MAX_VALUE)%1000L<ceilingChance){
                    int length=1+(int)((ceilingHash>>>12)% (caveBiome==3?4L:3L));
                    for(int n=0;n<length&&y-n>=bottom;n++){
                        if(chunk.getBlockId(x,y-n,z)!=AIR)break;
                        chunk.setBlockId(x,y-n,z,STONE);
                    }
                }else if(below==STONE&&y>floorFormationUntil
                        &&(floorHash&Long.MAX_VALUE)%1000L<floorChance){
                    int length=1+(int)((floorHash>>>12)% (caveBiome==3?4L:3L));
                    for(int n=0;n<length&&y+n<top;n++){
                        if(chunk.getBlockId(x,y+n,z)!=AIR)break;
                        chunk.setBlockId(x,y+n,z,STONE);
                    }
                    floorFormationUntil=y+length-1;
                }
            }
        }
    }

    /**
     * Adds mineral-stained and mossy stone along existing underground water.
     * Water blocks are never placed or removed here: lake dimensions and
     * waterfall paths remain entirely controlled by the terrain water masks.
     */
    private void decorateWaterEdges(BaseFullChunk chunk,int baseX,int baseZ,int[] surfaceHeights,int lo){
        for(int z=0;z<16;z++)for(int x=0;x<16;x++){
            int wx=baseX+x,wz=baseZ+z;
            double dx=wx-64.0,dz=wz-64.0;
            if(dx*dx+dz*dz<110.0*110.0)continue;
            int bottom=Math.max(lo+9,13),top=surfaceHeights[z*16+x]-7;
            for(int y=bottom;y<top;y++){
                if(chunk.getBlockId(x,y,z)!=STONE)continue;
                int wet=0;
                if(x>0&&chunk.getBlockId(x-1,y,z)==STILL_WATER)wet++;
                if(x<15&&chunk.getBlockId(x+1,y,z)==STILL_WATER)wet++;
                if(z>0&&chunk.getBlockId(x,y,z-1)==STILL_WATER)wet++;
                if(z<15&&chunk.getBlockId(x,y,z+1)==STILL_WATER)wet++;
                if(wet==0)continue;
                long hash=decorationHash(wx,y,wz,0x5741544552454447L);
                int roll=(int)((hash&Long.MAX_VALUE)%100L);
                // Irregular mossy seams are most visible where a wall meets water.
                if(roll<10+wet*5){
                    chunk.setBlockId(x,y,z,B_MOSSY_COBBLESTONE);
                }else if(wet>=2&&roll<14+wet*5&&chunk.getBlockId(x,y-1,z)==STONE){
                    // Small clay stains add colour without changing the waterline.
                    chunk.setBlockId(x,y,z,B_CLAY);
                }
            }
        }
    }

    /** A small, irregular mycelium garden with a pair of seed-selected mushrooms. */
    private void decorateFungalPatch(BaseFullChunk chunk,int x,int y,int z,long hash){
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
            int px=x+dx,pz=z+dz;
            if(px<1||px>14||pz<1||pz>14)continue;
            if(chunk.getBlockId(px,y-1,pz)==STONE&&chunk.getBlockId(px,y,pz)==AIR)
                chunk.setBlockId(px,y-1,pz,B_MYCELIUM);
        }
        if(chunk.getBlockId(x,y,z)==AIR)
            chunk.setBlockId(x,y,z,(hash&0x100L)==0?B_BROWN_MUSHROOM:B_RED_MUSHROOM);
        int sx=x+((hash&0x200L)==0?1:-1),sz=z+((hash&0x400L)==0?1:-1);
        if(sx>0&&sx<15&&sz>0&&sz<15&&chunk.getBlockId(sx,y-1,sz)==B_MYCELIUM
                &&chunk.getBlockId(sx,y,sz)==AIR)
            chunk.setBlockId(sx,y,sz,(hash&0x800L)==0?B_RED_MUSHROOM:B_BROWN_MUSHROOM);
    }

    /** Tall quartz spires with a luminous tip make crystal caverns readable at a glance. */
    private void decorateCrystalCluster(BaseFullChunk chunk,int x,int y,int z,long hash,int top){
        int height=2+(int)((hash>>>12)&3L);
        if(y+height>=top-1)return;
        for(int n=0;n<height;n++){
            if(chunk.getBlockId(x,y+n,z)!=AIR)return;
        }
        for(int n=0;n<height-1;n++)chunk.setBlockId(x,y+n,z,B_QUARTZ);
        chunk.setBlockId(x,y+height-1,z,B_GLOWSTONE);
        int sideX=x+((hash&0x100L)==0?1:-1);
        if(sideX>0&&sideX<15&&chunk.getBlockId(sideX,y-1,z)==STONE
                &&chunk.getBlockId(sideX,y,z)==AIR)
            chunk.setBlockId(sideX,y,z,B_QUARTZ);
    }

    private int terrainBiome(int x,int y,int z){return terrain.undergroundBiome(x,y,z);}

    /** Coordinate hash keeps cave decorations identical across chunk borders and reloads. */
    private static long decorationHash(int x,int y,int z,long salt){
        long h=salt+x*0x9E3779B97F4A7C15L+y*0xC2B2AE3D27D4EB4FL+z*0x165667B19E3779F9L;
        h=(h^(h>>>30))*0xBF58476D1CE4E5B9L;
        h=(h^(h>>>27))*0x94D049BB133111EBL;
        return h^(h>>>31);
    }

    private void shapeColumn(BaseFullChunk chunk,NexoraTerrain t,int x,int z,int wx,int wz,
            int target,double slope,double river,double lake,int lo,int hi){
        int surface=findSurface(chunk,x,z,lo,hi),oldBiome=chunk.getBiomeId(x,z);
        if(chunk.getBlockId(x,lo,z)==AIR){
            int y=lo,limit=Math.min(hi,Math.max(surface,target));
            while(y<=limit&&chunk.getBlockId(x,y,z)==AIR){chunk.setBlockId(x,y,z,y==lo?B_BEDROCK:STONE);y++;}
        }
        if(target>surface){for(int y=Math.max(surface+1,lo);y<=target;y++)chunk.setBlockId(x,y,z,STONE);}
        else if(target<surface){for(int y=surface;y>target;y--)chunk.setBlockId(x,y,z,AIR);}
        int depth=SEA-target;double patch=t.patch(wx,wz),climate=t.climate(wx,wz);
        boolean inlandLake=target>SEA&&target<SEA+4&&lake>0.68;
        boolean desert=oldBiome==BIOME_DESERT||oldBiome==BIOME_DESERT_HILLS,beach=false;
        boolean dryRegion=climate>0.34&&target>SEA+3&&target<155;
        boolean badlands=climate>0.58&&target>SEA+15&&slope<1.8;
        int top,filler,fillerDepth=3;
        if(target<SEA){
            if(depth<=6){top=B_SAND;filler=B_SAND;}
            else if(depth<=22){top=patch>0.12?B_GRAVEL:B_SAND;filler=top;}
            else{top=patch>0.20?B_CLAY:B_GRAVEL;filler=B_GRAVEL;fillerDepth=2;}
        }else if(target<=SEA+2&&slope<1.4){top=B_SAND;filler=B_SAND;beach=true;}
        else if(target>=t.snowLine(wx,wz)&&slope<1.6){top=B_SNOW;filler=STONE;fillerDepth=2;}
        else if(badlands){top=172;filler=172;fillerDepth=5;}
        else if(dryRegion){top=B_SAND;filler=24;fillerDepth=5;}
        else if(slope>=1.25||target>=215){top=STONE;filler=STONE;}
        else if(desert&&target<=110){top=B_SAND;filler=B_SAND;fillerDepth=4;}
        else if(target>=125&&patch>0.35){top=B_GRAVEL;filler=STONE;}
        else{top=GRASS;filler=DIRT;}
        chunk.setBlockId(x,target,z,top);
        for(int y=target-1;y>=Math.max(lo,target-fillerDepth);y--){
            int block=chunk.getBlockId(x,y,z);if(block!=AIR&&block!=STILL_WATER)chunk.setBlockId(x,y,z,filler);
        }
        if(target<SEA)for(int y=target+1;y<=SEA&&y<=hi;y++)chunk.setBlockId(x,y,z,STILL_WATER);
        else if(inlandLake){for(int y=target+1;y<=SEA+2&&y<=hi;y++)chunk.setBlockId(x,y,z,STILL_WATER);}
        int biome=oldBiome;
        if(target<SEA){biome=depth>=24?BIOME_DEEP_OCEAN:BIOME_OCEAN;if((river>0.5&&depth<=8)||lake>0.62)biome=BIOME_RIVER;}
        else if(inlandLake)biome=BIOME_LAKE;
        else{
            if(isWaterBiome(oldBiome))biome=patch>0.15?BIOME_FOREST:BIOME_PLAINS;
            if(dryRegion||badlands)biome=BIOME_DESERT;
            if(beach)biome=BIOME_BEACH;else if(target>=140)biome=BIOME_HILLS;
        }
        if(biome!=oldBiome)chunk.setBiomeId(x,z,biome);
    }
    private int findSurface(BaseFullChunk chunk,int x,int z,int lo,int hi){
        for(int y=hi;y>=lo;y--){int id=chunk.getBlockId(x,y,z);if(id!=AIR&&id!=STILL_WATER)return y;}
        return lo-1;
    }
    private static boolean isWaterBiome(int id){
        return id==BIOME_OCEAN||id==BIOME_RIVER||id==10||id==11||id==BIOME_DEEP_OCEAN||(id>=40&&id<=47);
    }
    private void detectBuildRange(BaseFullChunk chunk){
        minY=canUse(chunk,-64)?-64:0;maxY=canUse(chunk,319)?319:255;rangeKnown=true;
        LOG.info("NEXORA terrain build range: Y "+minY+".."+maxY);
    }
    private static boolean canUse(BaseFullChunk chunk,int y){
        try{int original=chunk.getBlockId(0,y,0),probe=original==STONE?DIRT:STONE;
            chunk.setBlockId(0,y,0,probe);boolean ok=chunk.getBlockId(0,y,0)==probe;
            chunk.setBlockId(0,y,0,original);return ok;
        }catch(RuntimeException exception){return false;}
    }
}