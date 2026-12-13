package ru.nexora.market;
import cn.nukkit.item.Item;
import cn.nukkit.nbt.tag.CompoundTag;
final class MarketIcons {
 static final String MARK="nexora_market_button";
 private MarketIcons(){}
 static Item numeric(int id,int meta){try{return Item.get(id,Math.max(0,meta),1);}catch(RuntimeException e){return Item.get(0,0,0);}}
 static Item named(String name,int id,int meta){try{Item i=Item.fromString(name);if(i!=null&&!i.isNull())return i.clone();}catch(RuntimeException ignored){}return numeric(id,meta);}
 static Item make(Item icon,String name,String... lore){Item item=icon.clone();item.setCount(1);item.setCustomName("§r"+name);if(lore.length>0)item.setLore(lore);CompoundTag tag=item.hasCompoundTag()?item.getNamedTag():new CompoundTag();tag.putByte(MARK,1);item.setNamedTag(tag);return item;}
 static boolean marked(Item item){return item!=null&&item.hasCompoundTag()&&item.getNamedTag().contains(MARK);}
 static Item frame(){return named("minecraft:gray_stained_glass_pane",160,7);}
 static Item paper(){return named("minecraft:paper",339,0);}
 static Item arrow(){return named("minecraft:arrow",262,0);}
 static Item barrier(){return named("minecraft:barrier",416,0);}
 static Item gold(){return named("minecraft:gold_ingot",266,0);}
 static Item emerald(){return named("minecraft:emerald",388,0);}
}