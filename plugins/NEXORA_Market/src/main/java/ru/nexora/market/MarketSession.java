package ru.nexora.market;
import java.util.HashMap;
import java.util.Map;
final class MarketSession {
 int x,y,z,token; long lastClick;
 MarketMenu current;
 final Map<Integer,Long> serverClosed=new HashMap<>();
}
