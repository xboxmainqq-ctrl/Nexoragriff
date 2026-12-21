package ru.nexora.market;

import cn.nukkit.Player;
import cn.nukkit.block.BlockID;
import cn.nukkit.blockentity.BlockEntity;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.inventory.InventoryClickEvent;
import cn.nukkit.event.inventory.InventoryTransactionEvent;
import cn.nukkit.event.player.PlayerDropItemEvent;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.event.player.PlayerQuitEvent;
import cn.nukkit.event.server.DataPacketReceiveEvent;
import cn.nukkit.inventory.transaction.action.InventoryAction;
import cn.nukkit.inventory.transaction.action.SlotChangeAction;
import cn.nukkit.item.Item;
import cn.nukkit.nbt.tag.CompoundTag;
import cn.nukkit.level.GlobalBlockPalette;
import cn.nukkit.level.Level;
import cn.nukkit.math.Vector3;
import cn.nukkit.network.protocol.BlockEntityDataPacket;
import cn.nukkit.network.protocol.ContainerClosePacket;
import cn.nukkit.network.protocol.InventoryTransactionPacket;
import cn.nukkit.network.protocol.UpdateBlockPacket;
import cn.nukkit.network.protocol.types.NetworkInventoryAction;
import ru.nexora.api.NEXORAAPI;
import ru.nexora.api.economy.EconomyService;
import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.utils.Config;
import java.io.File;
import java.io.IOException;
import java.nio.ByteOrder;
import java.util.*;

public final class NEXORAMarket extends PluginBase implements Listener {
 private static final String PREFIX="§6✦ NEXORA §8» ";
 private static final DateTimeFormatter HISTORY_DATE=DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
 private static final String DELIVERY_MARKER="nexora_market_delivery";
 private final Map<UUID,MarketSession> sessions=new HashMap<>();
 private EconomyService economy; private Config data; private String title,currency; private int openDelay; private boolean swapHalves;
 private final Set<String> purchaseLocks=new HashSet<>(),payoutLocks=new HashSet<>();
 private final Set<UUID> balanceLoads=new HashSet<>();
 private final Map<UUID,BigDecimal> balanceCache=new HashMap<>();
 private static final class Listing {
  String id,seller,name; UUID owner; int itemId,meta,count; long price,created,expires;
 }
 @Override public void onEnable(){
  saveDefaultConfig();
  NEXORAAPI api=NEXORAAPI.getInstance();
  economy=api==null||api.getServiceManager()==null?null:api.getServiceManager().get(EconomyService.class).orElse(null);
  if(economy==null){
   getLogger().error("NEXORA_Market требует NEXORA_API и NEXORA_DATA с EconomyService. Рынок отключён.");
   getServer().getPluginManager().disablePlugin(this);return;
  }
  data=new Config(new File(getDataFolder(),"listings.yml"),Config.YAML);
  if(!data.exists("listings")){data.set("listings",new LinkedHashMap<String,Object>());data.save();}
  title=getConfig().getString("menu.title","§l§6АУКЦИОН NEXORA");
  openDelay=Math.max(1,getConfig().getInt("menu.open-delay-ticks",12));
  swapHalves=getConfig().getBoolean("menu.swap-halves",false);
  currency=getConfig().getString("market.currency","монет");
  getServer().getPluginManager().registerEvents(this,this);
  getServer().getScheduler().scheduleDelayedTask(this,this::recoverPendingOperations,1);
  getLogger().info("NEXORA_Market 1.2.0 включён: /ah, API 3.0 EconomyService, валюта "+currency);
 }
 @Override public void onDisable(){
  for(Player p:getServer().getOnlinePlayers().values()){MarketSession s=sessions.get(p.getUniqueId());if(s==null)continue;s.token++;if(s.current!=null){MarketMenu m=s.current;s.current=null;closeServerWindow(p,m);}if(s.placed){s.placed=false;restore(p,s,s.x);restore(p,s,s.x+1);}removeButtons(p);}
  sessions.clear();if(data!=null)data.save();
 }
 boolean swapHalves(){return swapHalves;}
 MarketSession session(Player p){return sessions.get(p.getUniqueId());}
 private void runMain(Runnable action){getServer().getScheduler().scheduleTask(this,action);}
 private BigDecimal cachedBalance(Player player){
  UUID id=player.getUniqueId();
  BigDecimal cached=balanceCache.get(id);
  if(cached==null&&balanceLoads.add(id)){
   economy.getBalance(id).whenComplete((value,error)->runMain(()->{
    balanceLoads.remove(id);
    if(error!=null){getLogger().error("Не удалось прочитать баланс игрока "+player.getName(),error);return;}
    balanceCache.put(id,value);
    Player online=getServer().getPlayer(id).orElse(null);
    MarketSession session=sessions.get(id);
    if(online!=null&&session!=null&&session.current!=null)draw(online,session.current);
   }));
  }
  return cached==null?BigDecimal.ZERO:cached;
 }
 private boolean isInsufficientFunds(Throwable error){
  Throwable cause=error;
  while(cause.getCause()!=null&&cause.getCause()!=cause)cause=cause.getCause();
  return cause.getMessage()!=null&&cause.getMessage().toLowerCase(Locale.ROOT).contains("insufficient funds");
 }
 private String payoutPath(String id){return "pending-payouts."+id;}
 private boolean savePendingPayout(Listing l){
  String p=payoutPath(l.id);
  try{
   data.set(p+".seller",l.owner.toString());data.set(p+".seller-name",l.seller);
   data.set(p+".amount",l.price);data.set(p+".state","ready");data.save();
   Config check=new Config(new File(getDataFolder(),"listings.yml"),Config.YAML);
   boolean saved=check.getString(p+".state","").equals("ready")
       &&check.getString(p+".seller","").equals(l.owner.toString())
       &&check.getLong(p+".amount",0L)==l.price;
   data=check;
   if(saved)return true;
   getLogger().error("Выплата "+l.id+" не прошла проверку после сохранения.");
   if(check.exists(p+".state")){
    check.set(p,null);check.save();
    Config cleaned=new Config(new File(getDataFolder(),"listings.yml"),Config.YAML);
    data=cleaned;
    if(cleaned.exists(p+".state"))getLogger().error("КРИТИЧНО: не удалось откатить неподтверждённую выплату "+l.id+".");
   }
   return false;
  }catch(RuntimeException e){
   getLogger().error("Не удалось сохранить выплату "+l.id,e);
   try{
    data=new Config(new File(getDataFolder(),"listings.yml"),Config.YAML);
    if(data.exists(p+".state")){
     data.set(p,null);data.save();
     data=new Config(new File(getDataFolder(),"listings.yml"),Config.YAML);
     if(data.exists(p+".state"))getLogger().error("КРИТИЧНО: не удалось очистить частичную выплату "+l.id+".");
    }
   }catch(RuntimeException rollback){getLogger().error("Не удалось откатить выплату "+l.id,rollback);}
   return false;
  }
 }
 private void deliverPendingPayout(String id){
  String p=payoutPath(id);
  if(!data.exists(p+".state")||!data.getString(p+".state","").equals("ready")||!payoutLocks.add(id))return;
  UUID owner;long amount=data.getLong(p+".amount",0L);
  try{owner=UUID.fromString(data.getString(p+".seller",""));}catch(IllegalArgumentException e){payoutLocks.remove(id);getLogger().error("Повреждена выплата "+id);return;}
  if(amount<=0){payoutLocks.remove(id);getLogger().error("Некорректная сумма выплаты "+id);return;}
  economy.depositOnce(owner,"nexora-market:payout:"+id,BigDecimal.valueOf(amount),"NEXORA Market sale "+id)
   .whenComplete((transaction,error)->runMain(()->{
    payoutLocks.remove(id);
    if(error!=null){getLogger().error("Не удалось зачислить выплату "+id+"; она останется в очереди.",error);return;}
    balanceCache.remove(owner);
    data.set("completed-sales."+id,true);data.set(p,null);data.save();
    data=new Config(new File(getDataFolder(),"listings.yml"),Config.YAML);
    Player seller=getServer().getPlayer(owner).orElse(null);
    if(seller!=null)seller.sendMessage(PREFIX+"§aПолучена выплата с аукциона: "+money(amount)+".");
   }));
 }
 private void claimPayouts(Player p){
  UUID playerId=p.getUniqueId();boolean found=false;
  if(data.exists("pending-payouts"))for(String id:new ArrayList<>(data.getSection("pending-payouts").getKeys(false)))
   if(data.getString(payoutPath(id)+".seller","").equals(playerId.toString())){deliverPendingPayout(id);found=true;}
  if(data.exists("pending-deliveries"))for(String id:new ArrayList<>(data.getSection("pending-deliveries").getKeys(false)))
   if(data.getString("pending-deliveries."+id+".buyer","").equals(playerId.toString())){deliverPendingItem(id);found=true;}
  if(data.exists("pending-purchases"))for(String id:new ArrayList<>(data.getSection("pending-purchases").getKeys(false)))
   if(data.getString(purchasePath(id)+".buyer","").equals(playerId.toString())){processPendingPurchase(id,p);found=true;}
  if(!found)p.sendMessage(PREFIX+"§7Ожидающих выплат или предметов нет.");
  else p.sendMessage(PREFIX+"§7Проверяю ожидающие операции рынка...");
 }
 private String money(long n){return "§e"+n+" §6"+currency;}
 private List<Listing> listings(){List<Listing> out=new ArrayList<>();for(String id:data.getSection("listings").getKeys(false)){String p="listings."+id;try{if(data.exists("pending-payouts."+id+".state")||data.exists("pending-purchases."+id+".buyer")||data.getBoolean("completed-sales."+id,false))continue;Listing l=new Listing();l.id=id;l.owner=UUID.fromString(data.getString(p+".seller",""));l.seller=data.getString(p+".seller-name","Неизвестен");l.name=data.getString(p+".item-name","Предмет");l.itemId=data.getInt(p+".item-id",0);l.meta=data.getInt(p+".meta",0);l.count=data.getInt(p+".count",1);l.price=data.getLong(p+".price",0);l.created=data.getLong(p+".created",0);l.expires=data.getLong(p+".expires",0);if(l.itemId>0&&l.count>0&&l.price>0)out.add(l);}catch(Exception ignored){getLogger().warning("Пропущено повреждённое объявление "+id);}}out.sort(Comparator.comparingLong((Listing l)->l.created).reversed());return out;}
 private String path(String id){return "listings."+id;}
 private Item listingItem(Listing l){Item i=Item.get(l.itemId,l.meta,Math.min(l.count,64));return i==null||i.isNull()?MarketIcons.paper():i;}
 private boolean saveListing(Listing l){
  String p=path(l.id);
  try{
   data.set(p+".seller",l.owner.toString());data.set(p+".seller-name",l.seller);data.set(p+".item-name",l.name);
   data.set(p+".item-id",l.itemId);data.set(p+".meta",l.meta);data.set(p+".count",l.count);
   data.set(p+".price",l.price);data.set(p+".created",l.created);data.set(p+".expires",l.expires);
   data.save();
   Config check=new Config(new File(getDataFolder(),"listings.yml"),Config.YAML);
   boolean saved=check.exists(p+".seller")
       && check.getString(p+".seller","").equals(l.owner.toString())
       && check.getInt(p+".item-id",0)==l.itemId
       && check.getInt(p+".count",0)==l.count
       && check.getLong(p+".price",0L)==l.price;
   if(saved)return true;
   getLogger().error("Объявление "+l.id+" не прошло проверку после сохранения.");
  }catch(RuntimeException error){
   getLogger().error("Не удалось сохранить объявление "+l.id,error);
  }
  try{data.set(p,null);data.save();}catch(RuntimeException rollback){getLogger().error("Не удалось откатить объявление "+l.id,rollback);}
  return false;
 }
 private void deleteListing(String id){data.set(path(id),null);data.save();}
 private boolean deleteListingVerified(String id){
  String listingPath=path(id);
  try{
   data.set(listingPath,null);data.save();
   Config check=new Config(new File(getDataFolder(),"listings.yml"),Config.YAML);
   data=check;
   if(!check.exists(listingPath+".seller"))return true;
   getLogger().error("Не удалось подтвердить удаление объявления "+id+".");
  }catch(RuntimeException error){
   getLogger().error("Не удалось удалить объявление "+id,error);
   try{data=new Config(new File(getDataFolder(),"listings.yml"),Config.YAML);}catch(RuntimeException reload){getLogger().error("Не удалось перечитать listings.yml после ошибки удаления.",reload);}
  }
  return false;
 }
 private static boolean sameStack(Item actual,Item expected){
  if(expected==null||expected.isNull())return actual==null||actual.isNull();
  return actual!=null&&!actual.isNull()&&actual.getCount()==expected.getCount()&&actual.equals(expected,true,true);
 }
 private void giveOrDrop(Player player,Item item,String reason){
  if(item==null||item.isNull())return;
  Item[] leftovers=player.getInventory().addItem(item);
  if(leftovers==null)return;
  for(Item leftover:leftovers){
   if(leftover==null||leftover.isNull())continue;
   player.getLevel().dropItem(player,leftover,null,true,40);
   getLogger().warning("Остаток предмета ("+reason+") выброшен рядом с "+player.getName()+".");
  }
 }
 private int countOwned(UUID owner){int n=0;for(Listing l:listings())if(l.owner.equals(owner)&&l.expires>System.currentTimeMillis())n++;return n;}
 private boolean expired(Listing l){return l.expires<=System.currentTimeMillis();}
 @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
  // Nukkit may pass the invoked alias as the label on some builds; accept all declared aliases.
  if(!command.getName().equalsIgnoreCase("ah")
      && !label.equalsIgnoreCase("ah")
      && !label.equalsIgnoreCase("market")
      && !label.equalsIgnoreCase("auction"))return false;
  if(!(sender instanceof Player p)){sender.sendMessage("§cАукцион доступен только игроку.");return true;}
  if(args.length==0){open(p,"browse",0,null);return true;}
  switch(args[0].toLowerCase(Locale.ROOT)){
   case "sell" -> {sell(p,args);return true;}
   case "search" -> {if(args.length<2){p.sendMessage(PREFIX+"§cИспользование: /ah search <название>");return true;}open(p,"browse",0,null,String.join(" ",Arrays.copyOfRange(args,1,args.length)));return true;}
   case "expired" -> {open(p,"expired",0,null);return true;}
   case "claim" -> {claimPayouts(p);open(p,"expired",0,null);return true;}
   case "history" -> {showHistory(p,args);return true;}
   case "help" -> {help(p);return true;}
   default -> {help(p);return true;}
  }
 }
 private void help(Player p){p.sendMessage(PREFIX+"§e/ah §7— открыть рынок");p.sendMessage("§e/ah sell <цена> [количество] §7— выставить предмет из руки");p.sendMessage("§eКнопка «Мои предметы» в меню §7— управление объявлениями");
  p.sendMessage("§e/ah search <название> §7— поиск товара");p.sendMessage("§e/ah expired §7— забрать завершённые объявления");p.sendMessage("§e/ah claim §7— получить ожидающие выплаты продавцу");p.sendMessage("§e/ah history [страница] §7— история покупок и продаж");}
 private void sell(Player p,String[] args){
  if(args.length<2){p.sendMessage(PREFIX+"§cИспользование: /ah sell <цена> [количество]");return;}
  long price;int amount;
  try{price=Long.parseLong(args[1]);amount=args.length>2?Integer.parseInt(args[2]):p.getInventory().getItemInHand().getCount();}catch(NumberFormatException e){p.sendMessage(PREFIX+"§cЦена и количество должны быть числами.");return;}
  long min=getConfig().getLong("market.minimum-price",1),max=getConfig().getLong("market.maximum-price",1_000_000_000L);
  if(price<min||price>max){p.sendMessage(PREFIX+"§cЦена должна быть от "+min+" до "+max+".");return;}
  int limit=getConfig().getInt("market.max-listings-per-player",10);if(countOwned(p.getUniqueId())>=limit){p.sendMessage(PREFIX+"§cУ тебя уже максимальное количество активных объявлений: "+limit+".");return;}
  Item hand=p.getInventory().getItemInHand();
  if(hand==null||hand.isNull()||hand.getId()==0){p.sendMessage(PREFIX+"§cВозьми предмет в руку.");return;}
  if(hand.hasCompoundTag()||hand.hasCustomName()||hand.hasEnchantments()){p.sendMessage(PREFIX+"§cВ первой версии нельзя выставлять переименованные, зачарованные или особые предметы.");return;}
  amount=Math.min(hand.getCount(),amount);if(amount<=0){p.sendMessage(PREFIX+"§cКоличество должно быть больше нуля.");return;}
  Listing l=new Listing();l.id=UUID.randomUUID().toString().replace("-", "");l.owner=p.getUniqueId();l.seller=p.getName();l.name=hand.getName();l.itemId=hand.getId();l.meta=hand.getDamage();l.count=amount;l.price=price;l.created=System.currentTimeMillis();l.expires=l.created+Math.max(1,getConfig().getInt("market.listing-hours",48))*3_600_000L;
  if(!saveListing(l)){
   p.sendMessage(PREFIX+"§cНе удалось сохранить объявление. Предмет остался у тебя в руке.");
   return;
  }
  Item expected=hand.clone();
  expected.setCount(hand.getCount()-amount);
  if(expected.isNull())expected=Item.get(0,0,0);
  p.getInventory().setItemInHand(expected);
  if(!sameStack(p.getInventory().getItemInHand(),expected)){
   if(deleteListingVerified(l.id)){
    p.sendMessage(PREFIX+"§cИнвентарь не позволил забрать предмет. Объявление отменено, предмет остался у тебя.");
    return;
   }
   // If the listing cannot be rolled back, retry removing the hand item so it cannot be sold twice.
   p.getInventory().setItemInHand(expected);
   if(!sameStack(p.getInventory().getItemInHand(),expected)){
    getLogger().error("КРИТИЧНО: объявление "+l.id+" сохранено, но предмет остался в руке "+p.getName()+". Требуется ручная проверка.");
    p.sendMessage(PREFIX+"§cСбой инвентаря. Не используй этот предмет повторно и сообщи администрации: "+l.id);
    return;
   }
  }
  p.sendMessage(PREFIX+"§aВыставлено: §f"+l.name+" §7×"+amount+" §aза "+money(price)+".");open(p,"my",0,null);
 }
 private void open(Player p,String page,int index,String selected){open(p,page,index,selected,"");}
 private void open(Player p,String page,int index,String selected,String query){
  if(!p.isOnline())return;MarketSession s=sessions.computeIfAbsent(p.getUniqueId(),k->new MarketSession());
  if(s.current!=null){MarketMenu old=s.current;s.current=null;closeServerWindow(p,old);}
  int token=++s.token;try{showChests(p,s);}catch(IOException|RuntimeException e){restoreLater(p,s);getLogger().error("Не удалось показать аукцион",e);p.sendMessage(PREFIX+"§cНе удалось открыть аукцион.");return;}
  MarketMenu menu=new MarketMenu(this,title);menu.page=page;menu.index=Math.max(0,index);menu.selectedId=selected;menu.query=query==null?"":query.trim();
  getServer().getScheduler().scheduleDelayedTask(this,()->{if(!p.isOnline()||s.token!=token)return;s.current=menu;if(p.addWindow(menu)==-1){s.current=null;restoreLater(p,s);p.sendMessage(PREFIX+"§cНе удалось открыть меню.");}},openDelay);
 }
 void draw(Player p,MarketMenu m){m.reset();if("detail".equals(m.page))drawDetail(p,m);else drawList(p,m);m.fill();m.sendContents(p);}
 private void drawList(Player p,MarketMenu m){
  List<Listing> all=listings();List<Listing> filtered=new ArrayList<>();
  String needle=m.query.toLowerCase(Locale.ROOT);
  for(Listing l:all){boolean match=switch(m.page){case "my"->l.owner.equals(p.getUniqueId())&&!expired(l);case "expired"->l.owner.equals(p.getUniqueId())&&expired(l);default->!expired(l);};
   if(match&&!needle.isEmpty())match=l.name.toLowerCase(Locale.ROOT).contains(needle)||l.seller.toLowerCase(Locale.ROOT).contains(needle);
   if(match)filtered.add(l);}
  final int pageSize=35;int pages=Math.max(1,(filtered.size()+pageSize-1)/pageSize);m.index=Math.min(m.index,pages-1);
  m.set(4,MarketIcons.make(MarketIcons.gold(),"§6Баланс: §e"+cachedBalance(p).stripTrailingZeros().toPlainString()+" §6"+currency,"§7Объявлений: §f"+filtered.size(),needle.isEmpty()?"§7/ah search <название>":"§7Поиск: §f"+m.query),null);
  for(int i=0;i<pageSize&&m.index*pageSize+i<filtered.size();i++){Listing l=filtered.get(m.index*pageSize+i);Item icon=listingItem(l);String label=("my".equals(m.page)||"expired".equals(m.page))?"§e"+l.name:"§f"+l.name;
   int slot=productSlot(i);
   m.set(slot,MarketIcons.make(icon,label,"§7Количество: §f"+l.count,"§7Продавец: §f"+l.seller,"§7Цена: "+money(l.price),expired(l)?"§cСрок истёк":"§a▶ Нажми для просмотра"),q->{if("my".equals(m.page)){cancelListing(q,l.id);}else if("expired".equals(m.page)){claimListing(q,l.id);}else open(q,"detail",m.index,l.id);});}
  m.set(45,MarketIcons.make(MarketIcons.arrow(),"§e← На рынок"),q->open(q,"browse",0,null));
  m.set(46,MarketIcons.make(MarketIcons.paper(),"§bМои предметы","§7Твои активные объявления","§7Нажми, чтобы снять товар"),q->open(q,"my",0,null));
  if(m.index>0){int prev=m.index-1;m.set(47,MarketIcons.make(MarketIcons.paper(),"§7◀ Предыдущая"),q->open(q,m.page,prev,null,m.query));}
  m.set(49,MarketIcons.make(MarketIcons.emerald(),"§aАукцион NEXORA","§7/ah sell <цена> [кол-во]","§7/ah search <название> — поиск","§7/ah expired — возвраты"),null);
  if(m.index<pages-1){int next=m.index+1;m.set(51,MarketIcons.make(MarketIcons.paper(),"§7Следующая ▶"),q->open(q,m.page,next,null,m.query));}
  m.set(53,MarketIcons.make(MarketIcons.barrier(),"§cЗакрыть"),q->close(q));
 }
 private int productSlot(int index){if(index<8)return 16-index;index-=8;int row=2+index/9;int col=8-index%9;return row*9+col;}
 private void drawDetail(Player p,MarketMenu m){
  Listing l=find(m.selectedId);if(l==null||expired(l)){m.set(22,MarketIcons.make(MarketIcons.barrier(),"§cОбъявление недоступно"),null);m.set(45,MarketIcons.make(MarketIcons.arrow(),"§e← К рынку"),q->open(q,"browse",m.index,null));return;}
  Item item=listingItem(l);m.set(22,MarketIcons.make(item,"§f"+l.name,"§7Количество: §f"+l.count,"§7Продавец: §f"+l.seller,"§7Цена: "+money(l.price)),null);
  if(l.owner.equals(p.getUniqueId()))m.set(31,MarketIcons.make(MarketIcons.paper(),"§eЭто твоё объявление","§7Покупать собственный товар нельзя."),null);
  else m.set(31,MarketIcons.make(MarketIcons.emerald(),"§aКупить за "+l.price,"§7С баланса спишется "+money(l.price)),q->buy(q,l.id));
  m.set(45,MarketIcons.make(MarketIcons.arrow(),"§e← Назад"),q->open(q,"browse",m.index,null));
  m.set(53,MarketIcons.make(MarketIcons.barrier(),"§cЗакрыть"),q->close(q));
 }
 private Listing find(String id){if(id==null)return null;for(Listing l:listings())if(l.id.equals(id))return l;return null;}
 private String purchasePath(String id){return "pending-purchases."+id;}
 private boolean savePendingPurchase(Listing l,UUID buyer){
  String p=purchasePath(l.id);
  if(data.exists(p+".buyer")&&!data.getString(p+".buyer","").equals(buyer.toString()))return false;
  try{
   data.set(p+".buyer",buyer.toString());data.set(p+".seller",l.owner.toString());data.set(p+".seller-name",l.seller);
   data.set(p+".item-name",l.name);data.set(p+".item-id",l.itemId);data.set(p+".meta",l.meta);data.set(p+".count",l.count);
   data.set(p+".price",l.price);data.set(p+".created",l.created);data.set(p+".expires",l.expires);data.set(p+".state","reserved");
   data.save();
   Config check=new Config(new File(getDataFolder(),"listings.yml"),Config.YAML);
   boolean saved=check.getString(p+".buyer","").equals(buyer.toString())
       &&check.getString(p+".seller","").equals(l.owner.toString())
       &&check.getInt(p+".item-id",0)==l.itemId&&check.getInt(p+".meta",0)==l.meta
       &&check.getInt(p+".count",0)==l.count&&check.getLong(p+".price",0L)==l.price;
   data=check;
   if(saved)return true;
   getLogger().error("Резерв покупки "+l.id+" не прошёл проверку после сохранения.");
  }catch(RuntimeException error){getLogger().error("Не удалось зарезервировать объявление "+l.id,error);}
  return false;
 }
 private Listing pendingPurchaseListing(String id){
  String p=purchasePath(id);if(!data.exists(p+".buyer"))return null;
  try{Listing l=new Listing();l.id=id;l.owner=UUID.fromString(data.getString(p+".seller",""));
   l.seller=data.getString(p+".seller-name","Неизвестен");l.name=data.getString(p+".item-name","Предмет");
   l.itemId=data.getInt(p+".item-id",0);l.meta=data.getInt(p+".meta",0);l.count=data.getInt(p+".count",1);
   l.price=data.getLong(p+".price",0L);l.created=data.getLong(p+".created",0L);l.expires=data.getLong(p+".expires",0L);
   return l.itemId>0&&l.count>0&&l.price>0?l:null;
  }catch(RuntimeException error){getLogger().error("Повреждена ожидающая покупка "+id,error);return null;}
 }
 private boolean savePendingDelivery(Listing l,UUID buyer){
  String p="pending-deliveries."+l.id;
  if(data.exists(p+".buyer")&&!data.getString(p+".buyer","").equals(buyer.toString()))return false;
  try{
   data.set(p+".buyer",buyer.toString());data.set(p+".item-id",l.itemId);data.set(p+".meta",l.meta);
   data.set(p+".count",l.count);data.set(p+".item-name",l.name);data.set(p+".state","ready");data.save();
   Config check=new Config(new File(getDataFolder(),"listings.yml"),Config.YAML);
   boolean saved=check.getString(p+".buyer","").equals(buyer.toString())
       &&check.getInt(p+".item-id",0)==l.itemId&&check.getInt(p+".meta",0)==l.meta
       &&check.getInt(p+".count",0)==l.count;
   data=check;
   if(saved)return true;
   getLogger().error("Журнал выдачи предмета "+l.id+" не прошёл проверку после сохранения.");
  }catch(RuntimeException error){getLogger().error("Не удалось сохранить выдачу предмета "+l.id,error);}
  return false;
 }
 private boolean markSaleCompleted(String id){
  try{data.set("completed-sales."+id,true);data.save();
   Config check=new Config(new File(getDataFolder(),"listings.yml"),Config.YAML);data=check;
   return check.getBoolean("completed-sales."+id,false);
  }catch(RuntimeException error){getLogger().error("Не удалось отметить продажу "+id+" завершённой.",error);return false;}
 }
 private boolean clearPendingPurchase(String id){
  String p=purchasePath(id);
  try{data.set(p,null);data.save();Config check=new Config(new File(getDataFolder(),"listings.yml"),Config.YAML);data=check;return !check.exists(p+".buyer");}
  catch(RuntimeException error){getLogger().error("Не удалось очистить ожидающую покупку "+id,error);return false;}
 }
 private boolean deletePendingDelivery(String id){
  String p="pending-deliveries."+id;
  try{data.set(p,null);data.save();Config check=new Config(new File(getDataFolder(),"listings.yml"),Config.YAML);data=check;return !check.exists(p+".buyer");}
  catch(RuntimeException error){getLogger().error("Не удалось очистить выдачу предмета "+id,error);return false;}
 }
 private int countMarkedDelivery(Player buyer,String id){
  int total=0;
  for(Item stack:buyer.getInventory().getContents().values()){
   if(stack==null||stack.isNull())continue;
   CompoundTag tag=stack.getNamedTag();
   if(tag!=null&&id.equals(tag.getString(DELIVERY_MARKER)))total+=stack.getCount();
  }
  return total;
 }
 private void clearDeliveryMarkers(Player buyer,String id){
  for(Item stack:buyer.getInventory().getContents().values()){
   if(stack==null||stack.isNull())continue;
   CompoundTag tag=stack.getNamedTag();
   if(tag!=null&&id.equals(tag.getString(DELIVERY_MARKER))){
    tag.remove(DELIVERY_MARKER);
    stack.setNamedTag(tag);
   }
  }
 }
 private void deliverPendingItem(String id){
  String p="pending-deliveries."+id;if(!data.exists(p+".buyer"))return;
  UUID buyerId;try{buyerId=UUID.fromString(data.getString(p+".buyer",""));}catch(IllegalArgumentException error){getLogger().error("Повреждён получатель предмета "+id);return;}
  Player buyer=getServer().getPlayer(buyerId).orElse(null);if(buyer==null)return;
  int itemId=data.getInt(p+".item-id",0),meta=data.getInt(p+".meta",0),count=data.getInt(p+".count",0);
  Item item=Item.get(itemId,meta,count);if(item==null||item.isNull()||count<=0){getLogger().error("Повреждён предмет покупки "+id);return;}
  int delivered=countMarkedDelivery(buyer,id);
  if(delivered<count){
   Item remainder=item.clone();remainder.setCount(count-delivered);
   CompoundTag tag=remainder.getOrCreateNamedTag().putString(DELIVERY_MARKER,id);
   remainder.setNamedTag(tag);
   buyer.getInventory().addItem(remainder);
   delivered=countMarkedDelivery(buyer,id);
  }
  // Persist the marked inventory before deleting the durable delivery record.
  // If the server stops between these writes, recovery recognizes the marker and
  // only finishes cleanup instead of issuing the item a second time.
  try{buyer.save(false);}catch(RuntimeException error){getLogger().error("Не удалось сохранить инвентарь при выдаче покупки "+id,error);return;}
  if(delivered<count){
   buyer.sendMessage(PREFIX+"§eОсвободи место в инвентаре: предмет покупки "+id+" будет выдан автоматически.");
   return;
  }
  if(!deletePendingDelivery(id))return;
  clearDeliveryMarkers(buyer,id);
  try{buyer.save(false);}catch(RuntimeException error){getLogger().error("Не удалось сохранить очистку маркера выдачи "+id,error);}
 }
 private void processPendingPurchase(String id,Player buyer){
  if(!purchaseLocks.add(id))return;
  Listing l=pendingPurchaseListing(id);
  if(l==null){purchaseLocks.remove(id);getLogger().error("Не удалось прочитать ожидающую покупку "+id);return;}
  UUID buyerId;try{buyerId=UUID.fromString(data.getString(purchasePath(id)+".buyer",""));}catch(IllegalArgumentException error){purchaseLocks.remove(id);return;}
  if(buyer!=null&&!buyer.getUniqueId().equals(buyerId)){purchaseLocks.remove(id);return;}
  economy.withdrawOnce(buyerId,"nexora-market:purchase:"+id,BigDecimal.valueOf(l.price),"NEXORA Market purchase "+id)
   .whenComplete((transaction,error)->runMain(()->{
    if(error!=null){
     if(isInsufficientFunds(error)){
      if(!clearPendingPurchase(id))getLogger().error("Не удалось снять резерв покупки "+id+" после отказа по балансу.");
      Player online=getServer().getPlayer(buyerId).orElse(null);
      if(online!=null)online.sendMessage(PREFIX+"§cНедостаточно монет. Нужно: "+money(l.price));
     }else{
      getLogger().error("Покупка "+id+" ожидает повторной обработки; списание не подтверждено.",error);
      Player online=getServer().getPlayer(buyerId).orElse(null);
      if(online!=null)online.sendMessage(PREFIX+"§eПокупка временно задержана. Средства повторно не спишутся; используй /ah claim.");
     }
     purchaseLocks.remove(id);return;
    }
    balanceCache.remove(buyerId);
    boolean completed=data.getBoolean("completed-sales."+id,false);
    if(!savePendingPayout(l)||(!completed&&!savePendingDelivery(l,buyerId))){
     getLogger().error("Покупка "+id+" оплачена, но журнал завершения не сохранён. Она будет восстановлена автоматически.");
     Player online=getServer().getPlayer(buyerId).orElse(null);
     if(online!=null)online.sendMessage(PREFIX+"§eПокупка оплачена и ожидает завершения. Не покупай товар повторно; используй /ah claim.");
     purchaseLocks.remove(id);return;
    }
    if(!deleteListingVerified(id)||(!completed&&!markSaleCompleted(id))){
     getLogger().error("Покупка "+id+" оплачена; удаление объявления/фиксация продажи ожидает повтора.");
     purchaseLocks.remove(id);return;
    }
    if(!clearPendingPurchase(id)){
     getLogger().error("Покупка "+id+" завершена, но резерв остался в журнале.");
     purchaseLocks.remove(id);return;
    }
    deliverPendingPayout(id);deliverPendingItem(id);
    Player online=getServer().getPlayer(buyerId).orElse(null);
    if(online!=null){online.sendMessage(PREFIX+"§aТы купил §f"+l.name+" §7×"+l.count+" §aза "+money(l.price)+".");open(online,"browse",0,null);}
    Player seller=getServer().getPlayer(l.owner).orElse(null);
    if(seller!=null)seller.sendMessage(PREFIX+"§aТвой товар купили! Выплата: "+money(l.price)+".");
    purchaseLocks.remove(id);
   }));
 }
 private void showHistory(Player player,String[] args){
  int page=1;
  if(args.length>1){
   try{page=Integer.parseInt(args[1]);}catch(NumberFormatException error){player.sendMessage(PREFIX+"§cСтраница должна быть числом.");return;}
   if(page<1){player.sendMessage(PREFIX+"§cНомер страницы должен быть больше нуля.");return;}
  }
  final int requestedPage=page;
  player.sendMessage(PREFIX+"§7Загружаю историю рынка...");
  economy.getHistory(player.getUniqueId(),500).whenComplete((transactions,error)->runMain(()->{
   if(!player.isOnline())return;
   if(error!=null){getLogger().error("Не удалось загрузить историю рынка игрока "+player.getName(),error);player.sendMessage(PREFIX+"§cНе удалось загрузить историю. Попробуй позже.");return;}
   List<ru.nexora.api.economy.EconomyTransaction> marketTransactions=new ArrayList<>();
   if(transactions!=null)for(ru.nexora.api.economy.EconomyTransaction transaction:transactions){
    String description=transaction.description();
    if(description.startsWith("NEXORA Market purchase ")||description.startsWith("NEXORA Market sale "))marketTransactions.add(transaction);
   }
   int perPage=8,totalPages=Math.max(1,(marketTransactions.size()+perPage-1)/perPage);
   if(requestedPage>totalPages){player.sendMessage(PREFIX+"§cТакой страницы нет. Всего страниц: "+totalPages+".");return;}
   player.sendMessage(PREFIX+"§6История рынка §7("+requestedPage+"/"+totalPages+") §8— последние 500 операций экономики");
   if(marketTransactions.isEmpty()){player.sendMessage(PREFIX+"§7Покупок и продаж пока нет.");return;}
   int from=(requestedPage-1)*perPage,to=Math.min(from+perPage,marketTransactions.size());
   for(int i=from;i<to;i++){
    ru.nexora.api.economy.EconomyTransaction transaction=marketTransactions.get(i);
    String description=transaction.description();
    boolean purchase=description.startsWith("NEXORA Market purchase ");
    String details=description.substring(purchase?"NEXORA Market purchase ".length():"NEXORA Market sale ".length());
    if(details.length()>48)details=details.substring(0,45)+"...";
    String action=purchase?"§cПокупка":"§aПродажа";
    player.sendMessage("§8"+HISTORY_DATE.withZone(ZoneId.systemDefault()).format(transaction.createdAt())+" §7| "+action+" §f"+details+" §e"+transaction.amount().stripTrailingZeros().toPlainString()+" "+currency);
   }
   if(totalPages>1)player.sendMessage(PREFIX+"§7Следующая: /ah history "+(requestedPage<totalPages?requestedPage+1:1)+" §8| §7Предыдущая: /ah history "+(requestedPage>1?requestedPage-1:totalPages));
  }));
 }
 private void buy(Player buyer,String id){
  Listing l=find(id);if(l==null||expired(l)){buyer.sendMessage(PREFIX+"§cОбъявление уже недоступно.");open(buyer,"browse",0,null);return;}
  if(l.owner.equals(buyer.getUniqueId())){buyer.sendMessage(PREFIX+"§cНельзя покупать собственный товар.");return;}
  if(!fits(buyer,listingItem(l))){buyer.sendMessage(PREFIX+"§cОсвободи место в инвентаре.");return;}
  if(!savePendingPurchase(l,buyer.getUniqueId())){
   buyer.sendMessage(PREFIX+"§cОбъявление уже зарезервировано или не удалось сохранить покупку.");return;
  }
  buyer.sendMessage(PREFIX+"§7Покупка обрабатывается...");
  processPendingPurchase(id,buyer);
 }
 private static boolean fits(Player player,Item stack){
  int size=player.getInventory().getSize();Item[] slots=new Item[size];
  for(int i=0;i<size;i++){Item cur=player.getInventory().getItem(i);slots[i]=cur==null?Item.get(0,0,0):cur.clone();}
  int left=stack.getCount(),max=Math.max(1,stack.getMaxStackSize());
  for(int i=0;i<size&&left>0;i++){Item slot=slots[i];if(slot.isNull()||!slot.equals(stack,true,true)||slot.getCount()>=max)continue;int moved=Math.min(max-slot.getCount(),left);slot.setCount(slot.getCount()+moved);left-=moved;}
  for(int i=0;i<size&&left>0;i++)if(slots[i].isNull()){Item placed=stack.clone();placed.setCount(Math.min(max,left));slots[i]=placed;left-=placed.getCount();}
  return left==0;
 }
 private void cancelListing(Player p,String id){
  Listing l=find(id);if(l==null||!l.owner.equals(p.getUniqueId()))return;
  Item item=listingItem(l);if(!p.getInventory().canAddItem(item)){p.sendMessage(PREFIX+"§cОсвободи место в инвентаре, чтобы снять объявление.");return;}
  if(!deleteListingVerified(id)){p.sendMessage(PREFIX+"§cНе удалось безопасно снять объявление. Оно сохранено, попробуй позже.");return;}
  giveOrDrop(p,item,"cancelled listing "+id);p.sendMessage(PREFIX+"§aОбъявление снято, предмет возвращён.");open(p,"my",0,null);
 }
 private void claimListing(Player p,String id){
  Listing l=find(id);if(l==null||!l.owner.equals(p.getUniqueId())||!expired(l))return;
  Item item=listingItem(l);if(!p.getInventory().canAddItem(item)){p.sendMessage(PREFIX+"§cОсвободи место в инвентаре.");return;}
  if(!deleteListingVerified(id)){p.sendMessage(PREFIX+"§cНе удалось безопасно вернуть предмет. Объявление сохранено, попробуй позже.");return;}
  giveOrDrop(p,item,"expired listing "+id);p.sendMessage(PREFIX+"§aПредмет возвращён из завершённого объявления.");open(p,"expired",0,null);
 }
 @EventHandler public void onJoin(PlayerJoinEvent e){
  getServer().getScheduler().scheduleDelayedTask(this,()->{
   Player p=e.getPlayer();if(!p.isOnline())return;UUID id=p.getUniqueId();
   if(data.exists("pending-payouts"))for(String sale:new ArrayList<>(data.getSection("pending-payouts").getKeys(false)))
    if(data.getString(payoutPath(sale)+".seller","").equals(id.toString()))deliverPendingPayout(sale);
   if(data.exists("pending-deliveries"))for(String sale:new ArrayList<>(data.getSection("pending-deliveries").getKeys(false)))
    if(data.getString("pending-deliveries."+sale+".buyer","").equals(id.toString()))deliverPendingItem(sale);
   if(data.exists("pending-purchases"))for(String sale:new ArrayList<>(data.getSection("pending-purchases").getKeys(false)))
    if(data.getString(purchasePath(sale)+".buyer","").equals(id.toString()))processPendingPurchase(sale,p);
  },20);
 }
 private void recoverPendingOperations(){
  if(data.exists("pending-purchases"))for(String id:new ArrayList<>(data.getSection("pending-purchases").getKeys(false)))processPendingPurchase(id,null);
  if(data.exists("pending-payouts"))for(String id:new ArrayList<>(data.getSection("pending-payouts").getKeys(false)))deliverPendingPayout(id);
  if(data.exists("pending-deliveries"))for(String id:new ArrayList<>(data.getSection("pending-deliveries").getKeys(false)))deliverPendingItem(id);
 }
 @EventHandler public void onQuit(PlayerQuitEvent e){UUID id=e.getPlayer().getUniqueId();sessions.remove(id);balanceCache.remove(id);balanceLoads.remove(id);}
 private void close(Player p){MarketSession s=sessions.get(p.getUniqueId());if(s==null||s.current==null)return;MarketMenu m=s.current;s.current=null;closeServerWindow(p,m);}
 void onWindowClosed(Player p,MarketMenu m){MarketSession s=sessions.get(p.getUniqueId());if(s==null)return;if(s.current==m)s.current=null;s.token++;restoreLater(p,s);getServer().getScheduler().scheduleDelayedTask(this,()->removeButtons(p),2);}
 private void closeServerWindow(Player p,MarketMenu m){int id=p.getWindowId(m);if(id>=0){MarketSession s=sessions.get(p.getUniqueId());if(s!=null){s.serverClosed.values().removeIf(t->t<System.currentTimeMillis());s.serverClosed.put(id,System.currentTimeMillis()+10000);}}p.removeWindow(m);}
 private void showChests(Player p,MarketSession s)throws IOException{if(!s.placed)choosePosition(p,s);p.dataPacket(chestBlock(p,s.x,s.y,s.z));p.dataPacket(chestBlock(p,s.x+1,s.y,s.z));p.dataPacket(chestData(s.x,s.y,s.z,s.x+1,true));p.dataPacket(chestData(s.x+1,s.y,s.z,s.x,false));s.placed=true;}
 private UpdateBlockPacket chestBlock(Player p,int x,int y,int z){UpdateBlockPacket b=new UpdateBlockPacket();b.blockRuntimeId=GlobalBlockPalette.getOrCreateRuntimeId(p.protocol,BlockID.CHEST,0);b.flags=UpdateBlockPacket.FLAG_ALL_PRIORITY;b.x=x;b.y=y;b.z=z;return b;}
 private BlockEntityDataPacket chestData(int x,int y,int z,int pairX,boolean lead)throws IOException{BlockEntityDataPacket b=new BlockEntityDataPacket();b.x=x;b.y=y;b.z=z;b.namedTag=cn.nukkit.nbt.NBTIO.write(new cn.nukkit.nbt.tag.CompoundTag().putString("id",BlockEntity.CHEST).putInt("x",x).putInt("y",y).putInt("z",z).putString("CustomName",title).putInt("pairx",pairX).putInt("pairz",z).putBoolean("pairlead",lead),ByteOrder.LITTLE_ENDIAN,true);return b;}
 private void choosePosition(Player p,MarketSession s){Level level=p.getLevel();int x=p.getPosition().getFloorX(),y=p.getPosition().getFloorY(),z=p.getPosition().getFloorZ();int min=level.getDimensionData().getMinHeight(),max=level.getDimensionData().getMaxHeight();int chosen=Math.max(min,Math.min(max-1,y+2));for(int dy=2;dy<=4;dy++){int yy=y+dy;if(yy>=min&&yy<max&&level.getBlock(new Vector3(x,yy,z)).getId()==0&&level.getBlock(new Vector3(x+1,yy,z)).getId()==0){chosen=yy;break;}}s.level=level;s.x=x;s.y=chosen;s.z=z;}
 private void restoreLater(Player p,MarketSession s){int token=s.token;getServer().getScheduler().scheduleDelayedTask(this,()->{if(s.token!=token||s.current!=null||!s.placed)return;s.placed=false;if(!p.isOnline())return;restore(p,s,s.x);restore(p,s,s.x+1);},3);}
 private void restore(Player p,MarketSession s,int x){Level level=s.level!=null?s.level:p.getLevel();UpdateBlockPacket b=new UpdateBlockPacket();b.blockRuntimeId=GlobalBlockPalette.getOrCreateRuntimeId(p.protocol,level.getBlock(new Vector3(x,s.y,s.z)).getFullId());b.flags=UpdateBlockPacket.FLAG_ALL_PRIORITY;b.x=x;b.y=s.y;b.z=s.z;p.dataPacket(b);}
 @EventHandler public void onPacket(DataPacketReceiveEvent e){
  if(e.getPacket() instanceof ContainerClosePacket c){MarketSession s=sessions.get(e.getPlayer().getUniqueId());if(s!=null&&!s.serverClosed.isEmpty()){s.serverClosed.values().removeIf(t->t<System.currentTimeMillis());Integer key=s.serverClosed.containsKey(c.windowId)?c.windowId:(c.windowId==-1&&!s.serverClosed.isEmpty()?s.serverClosed.keySet().iterator().next():null);if(key!=null){s.serverClosed.remove(key);e.setCancelled();}}return;}
  if(!(e.getPacket() instanceof InventoryTransactionPacket packet)||(packet.transactionType!=InventoryTransactionPacket.TYPE_NORMAL&&packet.transactionType!=InventoryTransactionPacket.TYPE_MISMATCH))return;
  Player p=e.getPlayer();MarketSession s=sessions.get(p.getUniqueId());if(s==null||s.current==null)return;int wid=p.getWindowId(s.current);if(wid<0)return;
  for(NetworkInventoryAction a:packet.actions)if(a!=null&&a.sourceType==NetworkInventoryAction.SOURCE_CONTAINER&&a.windowId==wid&&a.inventorySlot>=0&&a.inventorySlot<MarketMenu.SIZE){e.setCancelled();click(p,s.current,a.inventorySlot);return;}
 }
 @EventHandler public void onTransaction(InventoryTransactionEvent e){for(InventoryAction a:e.getTransaction().getActionList())if(a instanceof SlotChangeAction s&&s.getInventory() instanceof MarketMenu m){e.setCancelled();Player p=e.getTransaction().getSource();if(p!=null)click(p,m,s.getSlot());return;}}
 @EventHandler public void onInventoryClick(InventoryClickEvent e){if(e.getInventory() instanceof MarketMenu m){e.setCancelled();click(e.getPlayer(),m,e.getSlot());}}
 private void click(Player p,MarketMenu m,int slot){
  MarketSession s=sessions.get(p.getUniqueId());
  if(s==null||s.current!=m)return;
  MarketButton b=m.buttonAt(slot);
  if(b==null||b.click()==null)return;
  long now=System.currentTimeMillis();
  if(now-s.lastClick<250)return;
  s.lastClick=now;
  MarketClick action=b.click();
  // Bedrock may send ContainerClose immediately after an inventory click.
  // onWindowClosed clears s.current before this one-tick callback runs.
  // Keep the already validated click alive when the same session has no
  // replacement menu; otherwise the purchase action is silently discarded.
  getServer().getScheduler().scheduleDelayedTask(this,()->{
   if(p.isOnline()&&sessions.get(p.getUniqueId())==s&&(s.current==m||s.current==null)){
    try{action.run(p);}catch(RuntimeException error){getLogger().error("Ошибка обработки нажатия в аукционе.",error);p.sendMessage(PREFIX+"§cНе удалось выполнить действие аукциона.");}
   }
  },1);
 }
 @EventHandler public void onDrop(PlayerDropItemEvent e){if(MarketIcons.marked(e.getItem()))e.setCancelled();}
 private void removeButtons(Player p){if(!p.isOnline())return;for(Map.Entry<Integer,Item> e:p.getInventory().getContents().entrySet())if(MarketIcons.marked(e.getValue()))p.getInventory().clear(e.getKey());if(MarketIcons.marked(p.getCursorInventory().getItem(0)))p.getCursorInventory().clear(0);}
}