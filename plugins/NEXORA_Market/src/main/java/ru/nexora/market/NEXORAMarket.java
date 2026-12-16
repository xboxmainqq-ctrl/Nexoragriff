package ru.nexora.market;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerFormRespondedEvent;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.event.player.PlayerQuitEvent;
import cn.nukkit.form.element.ElementButton;
import cn.nukkit.form.response.FormResponseSimple;
import cn.nukkit.form.window.FormWindowSimple;
import cn.nukkit.item.Item;
import ru.nexora.api.NEXORAAPI;
import ru.nexora.api.economy.EconomyService;
import java.math.BigDecimal;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.utils.Config;
import java.io.File;
import java.util.*;
import java.util.function.Consumer;

public final class NEXORAMarket extends PluginBase implements Listener {
 private static final String PREFIX="§6✦ NEXORA §8» ";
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
  sessions.clear();
  if(data!=null)data.save();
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
    // The next menu opening will display the freshly loaded balance.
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
   case "help" -> {help(p);return true;}
   default -> {help(p);return true;}
  }
 }
 private void help(Player p){p.sendMessage(PREFIX+"§e/ah §7— открыть рынок");p.sendMessage("§e/ah sell <цена> [количество] §7— выставить предмет из руки");p.sendMessage("§eКнопка «Мои предметы» в меню §7— управление объявлениями");
  p.sendMessage("§e/ah search <название> §7— поиск товара");p.sendMessage("§e/ah expired §7— забрать завершённые объявления");p.sendMessage("§e/ah claim §7— получить ожидающие выплаты продавцу");}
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
  if(!p.isOnline())return;
  MarketSession s=sessions.computeIfAbsent(p.getUniqueId(),k->new MarketSession());
  s.page=page;s.index=Math.max(0,index);s.selectedId=selected;s.query=query==null?"":query.trim();
  renderForm(p,s);
 }
 private void renderForm(Player p,MarketSession s){
  if(!p.isOnline())return;
  FormWindowSimple form;
  List<Consumer<Player>> actions=new ArrayList<>();
  if("detail".equals(s.page)){
   Listing l=find(s.selectedId);
   if(l==null||expired(l)){p.sendMessage(PREFIX+"§cОбъявление уже недоступно.");open(p,"browse",s.index,null,s.query);return;}
   String content="§f"+l.name+"\n§7Количество: §f"+l.count+"\n§7Продавец: §f"+l.seller+"\n§7Цена: "+money(l.price);
   form=new FormWindowSimple(title,content);
   if(!l.owner.equals(p.getUniqueId())){
    form.addButton(new ElementButton("§aКупить за "+l.price+" "+currency));
    actions.add(q->buy(q,l.id));
   }else{
    form.addButton(new ElementButton("§eЭто твоё объявление"));
    actions.add(q->q.sendMessage(PREFIX+"§7Собственный товар купить нельзя."));
   }
   form.addButton(new ElementButton("§e← Назад к рынку"));
   actions.add(q->open(q,"browse",s.index,null,s.query));
  }else{
   List<Listing> filtered=new ArrayList<>();
   String needle=s.query.toLowerCase(Locale.ROOT);
   for(Listing l:listings()){
    boolean match=switch(s.page){
     case "my" -> l.owner.equals(p.getUniqueId())&&!expired(l);
     case "expired" -> l.owner.equals(p.getUniqueId())&&expired(l);
     default -> !expired(l);
    };
    if(match&&!needle.isEmpty())match=l.name.toLowerCase(Locale.ROOT).contains(needle)||l.seller.toLowerCase(Locale.ROOT).contains(needle);
    if(match)filtered.add(l);
   }
   final int pageSize=18;
   int pages=Math.max(1,(filtered.size()+pageSize-1)/pageSize);
   s.index=Math.min(s.index,pages-1);
   String balance=balanceCache.containsKey(p.getUniqueId())
      ?balanceCache.get(p.getUniqueId()).stripTrailingZeros().toPlainString()+" "+currency
      :"загружается…";
   String section=switch(s.page){case "my"->"Мои объявления";case "expired"->"Завершённые объявления";default->"Все предложения";};
   String content="§7"+section+"\n§7Баланс: §e"+balance+"\n§7Объявлений: §f"+filtered.size()
      +(needle.isEmpty()?"":"\n§7Поиск: §f"+s.query)
      +"\n§8Нажми на товар, чтобы открыть действие.";
   form=new FormWindowSimple(title,content);
   int from=s.index*pageSize,to=Math.min(filtered.size(),from+pageSize);
   for(int i=from;i<to;i++){
    Listing l=filtered.get(i);
    String label="§f"+l.name+" §7×"+l.count+"\n§e"+l.price+" "+currency+" §8| §7"+l.seller;
    if("my".equals(s.page))label+="\n§cНажми, чтобы снять объявление";
    else if("expired".equals(s.page))label+="\n§eНажми, чтобы вернуть предмет";
    form.addButton(new ElementButton(label));
    if("my".equals(s.page))actions.add(q->cancelListing(q,l.id));
    else if("expired".equals(s.page))actions.add(q->claimListing(q,l.id));
    else actions.add(q->open(q,"detail",s.index,l.id,s.query));
   }
   if(filtered.isEmpty()){
    form.addButton(new ElementButton("§7Объявлений пока нет"));
    actions.add(q->{});
   }
   if(s.index>0){
    form.addButton(new ElementButton("§e← Предыдущая страница"));
    int previous=s.index-1;
    actions.add(q->open(q,s.page,previous,null,s.query));
   }
   if(s.index<pages-1){
    form.addButton(new ElementButton("§eСледующая страница →"));
    int next=s.index+1;
    actions.add(q->open(q,s.page,next,null,s.query));
   }
   if("browse".equals(s.page)){
    form.addButton(new ElementButton("§bМои предметы"));
    actions.add(q->open(q,"my",0,null));
    form.addButton(new ElementButton("§6Истёкшие объявления"));
    actions.add(q->open(q,"expired",0,null));
   }else{
    form.addButton(new ElementButton("§e← На рынок"));
    actions.add(q->open(q,"browse",0,null));
    if("my".equals(s.page)){
     form.addButton(new ElementButton("§6Истёкшие объявления"));
     actions.add(q->open(q,"expired",0,null));
    }else{
     form.addButton(new ElementButton("§bМои предметы"));
     actions.add(q->open(q,"my",0,null));
    }
   }
  }
  s.formActions=actions;
  s.formId=p.showFormWindow(form);
 }
 @EventHandler public void onFormResponded(PlayerFormRespondedEvent event){
  Player p=event.getPlayer();
  MarketSession s=sessions.get(p.getUniqueId());
  if(s==null||s.formId!=event.getFormID())return;
  s.formId=-1;
  if(!(event.getResponse() instanceof FormResponseSimple response)){s.formActions=List.of();return;}
  int button=response.getClickedButtonId();
  List<Consumer<Player>> actions=s.formActions;
  s.formActions=List.of();
  if(button<0||button>=actions.size())return;
  actions.get(button).accept(p);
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
 private void deliverPendingItem(String id){
  String p="pending-deliveries."+id;if(!data.exists(p+".buyer"))return;
  UUID buyerId;try{buyerId=UUID.fromString(data.getString(p+".buyer",""));}catch(IllegalArgumentException error){getLogger().error("Повреждён получатель предмета "+id);return;}
  Player buyer=getServer().getPlayer(buyerId).orElse(null);if(buyer==null)return;
  int itemId=data.getInt(p+".item-id",0),meta=data.getInt(p+".meta",0),count=data.getInt(p+".count",0);
  Item item=Item.get(itemId,meta,count);if(item==null||item.isNull()||count<=0){getLogger().error("Повреждён предмет покупки "+id);return;}
  // Remove the durable claim before delivery: a crash can never duplicate the item.
  if(!deletePendingDelivery(id))return;
  giveOrDrop(buyer,item,"market purchase "+id);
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
 @EventHandler public void onQuit(PlayerQuitEvent e){
  UUID id=e.getPlayer().getUniqueId();
  sessions.remove(id);balanceCache.remove(id);balanceLoads.remove(id);
 }
}