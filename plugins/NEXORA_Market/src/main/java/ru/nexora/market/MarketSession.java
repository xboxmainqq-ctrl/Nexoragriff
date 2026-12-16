package ru.nexora.market;

import cn.nukkit.Player;
import java.util.List;
import java.util.function.Consumer;

final class MarketSession {
 int formId=-1;
 int index;
 String page="browse";
 String selectedId;
 String query="";
 List<Consumer<Player>> formActions=List.of();
}
