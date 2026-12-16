package ru.nexora.market;
import cn.nukkit.level.Level;
import java.util.HashMap;
import java.util.Map;
final class MarketSession {
 int x,y,z,token; Level level; boolean placed; long lastClick;
 MarketMenu current;
 final Map<Integer,Long> serverClosed=new HashMap<>();
}
