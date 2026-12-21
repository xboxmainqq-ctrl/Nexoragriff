package ru.nexora.market;
import cn.nukkit.Player;
import cn.nukkit.inventory.ContainerInventory;
import cn.nukkit.inventory.InventoryType;
import cn.nukkit.item.Item;
import cn.nukkit.network.protocol.ContainerOpenPacket;
import java.util.Arrays;
final class MarketMenu extends ContainerInventory {
 static final int SIZE=54;
 private final NEXORAMarket plugin; private final String title; private final MarketButton[] buttons=new MarketButton[SIZE];
 String page="browse"; int index=0; String selectedId; String query="";
 MarketMenu(NEXORAMarket plugin,String title){super(null,InventoryType.DOUBLE_CHEST);this.plugin=plugin;this.title=title;}
 @Override public String getTitle(){return title;}
 private int physical(int slot){return plugin.swapHalves()?(slot+27)%SIZE:slot;}
 void reset(){Arrays.fill(buttons,null);for(int i=0;i<SIZE;i++)clear(i,false);}
 void set(int slot,Item item,MarketClick click){if(slot<0||slot>=SIZE)return;int p=physical(slot);buttons[p]=new MarketButton(item,click);setItem(p,item,false);}
 MarketButton buttonAt(int slot){return slot>=0&&slot<SIZE?buttons[slot]:null;}
 void fill(){for(int i=0;i<SIZE;i++)if(buttons[physical(i)]==null)set(i,MarketIcons.make(MarketIcons.frame(),"§8 "),null);}
 @Override public void onOpen(Player player){viewers.add(player);MarketSession s=plugin.session(player);if(s==null)return;ContainerOpenPacket p=new ContainerOpenPacket();p.windowId=player.getWindowId(this);p.type=getType().getNetworkType();p.x=s.x;p.y=s.y;p.z=s.z;player.dataPacket(p);plugin.draw(player,this);}
 @Override public void onClose(Player player){super.onClose(player);plugin.onWindowClosed(player,this);}
}