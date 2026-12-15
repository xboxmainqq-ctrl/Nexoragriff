package ru.nexora.api.gui;

import ru.nexora.api.platform.NexoraItem;
import ru.nexora.api.platform.NexoraPlayer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A simple paginated collection of menu buttons.
 * Nine bottom-row slots are reserved for previous/page/next controls.
 */
public final class NexoraMenuBook {
    private final List<NexoraMenu> pages = new ArrayList<>();
    private final int size;
    private final String title;

    private NexoraMenuBook(String title, int size, List<NexoraMenuButton> content) {
        if (size != 27 && size != 54) {
            throw new IllegalArgumentException("Menu size must be 27 or 54 slots");
        }
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Menu title must not be blank");
        }
        if (content == null) {
            throw new IllegalArgumentException("Content must not be null");
        }
        this.size = size;
        this.title = title;

        int contentSlots = size - 9;
        int pageCount = Math.max(1, (content.size() + contentSlots - 1) / contentSlots);
        for (int pageIndex = 0; pageIndex < pageCount; pageIndex++) {
            NexoraMenu page = NexoraMenu.create(size, title + " §8(" + (pageIndex + 1) + "/" + pageCount + ")");
            int from = pageIndex * contentSlots;
            int to = Math.min(content.size(), from + contentSlots);
            for (int i = from; i < to; i++) {
                page.setButton(i - from, content.get(i));
            }

            int previousSlot = size - 9;
            int infoSlot = size - 5;
            int nextSlot = size - 1;

            if (pageIndex > 0) {
                final int targetPage = pageIndex - 1;
                page.setButton(previousSlot, NexoraMenuButton.builder(new NexoraItem(262, 0, 1))
                    .name("§e← Назад")
                    .lore("§7Предыдущая страница")
                    .onClick(click -> click.menuService().open(click.player(), pages.get(targetPage)))
                    .build());
            }

            page.setButton(infoSlot, NexoraMenuButton.builder(new NexoraItem(339, 0, 1))
                .name("§bСтраница " + (pageIndex + 1) + " из " + pageCount)
                .lore("§7Всего элементов: " + content.size())
                .build());

            if (pageIndex < pageCount - 1) {
                final int targetPage = pageIndex + 1;
                page.setButton(nextSlot, NexoraMenuButton.builder(new NexoraItem(262, 0, 1))
                    .name("§aВперёд →")
                    .lore("§7Следующая страница")
                    .onClick(click -> open(click.menuService(), click.player(), targetPage))
                    .build());
            }
            pages.add(page);
        }
    }

    public static NexoraMenuBook fromButtons(String title, int size, List<NexoraMenuButton> content) {
        return new NexoraMenuBook(title, size, List.copyOf(content));
    }

    public int pageCount() { return pages.size(); }
    public int size() { return size; }
    public String title() { return title; }

    public NexoraMenu getPage(int pageIndex) {
        if (pageIndex < 0 || pageIndex >= pages.size()) {
            throw new IndexOutOfBoundsException("Page out of range: " + pageIndex);
        }
        return pages.get(pageIndex);
    }

    public List<NexoraMenu> pages() {
        return Collections.unmodifiableList(pages);
    }

    public boolean open(NexoraMenuService service, NexoraPlayer player, int pageIndex) {
        if (service == null) {
            throw new IllegalArgumentException("Menu service must not be null");
        }
        return service.open(player, getPage(pageIndex));
    }

    // Callback helper is intentionally resolved through the service attached to the click.
    private static boolean open(NexoraMenuService service, NexoraPlayer player, int pageIndex) {
        return service != null && service.open(player, CURRENT_BOOK.get().getPage(pageIndex));
    }

    private static final ThreadLocal<NexoraMenuBook> CURRENT_BOOK = new ThreadLocal<>();
}
