package com.macro;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

public class MacroScreen extends Screen {
    private static final int PER_PAGE = 5;
    private int page = 0;
    private String name = "vender";

    public MacroScreen() {
        super(Text.literal("Macro Gravador"));
    }

    @Override
    protected void init() {
        Data data = MacroMod.data;
        int x = width / 2 - 110;

        TextFieldWidget field = new TextFieldWidget(textRenderer, x, 30, 140, 20, Text.literal("Nome"));
        field.setText(name);
        field.setChangedListener(s -> name = s);
        addDrawableChild(field);
        button("Gravar", x + 145, 30, 75, () -> {
            if (name.isBlank()) return;
            close();
            MacroMod.engine.startRecording(name.trim());
        });

        List<String> names = new ArrayList<>(data.macros.keySet());
        int pages = Math.max(1, (names.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.max(0, Math.min(page, pages - 1));
        for (int i = 0; i < PER_PAGE && page * PER_PAGE + i < names.size(); i++) {
            String macro = names.get(page * PER_PAGE + i);
            int y = 56 + i * 22;
            String label = (macro.equals(data.selected) ? "> " : "") + macro + " (" + data.macros.get(macro).size() + " passos)";
            button(label, x, y, 195, () -> {
                MacroMod.engine.stop("macro trocada");
                data.selected = macro;
                data.save();
                clearAndInit();
            });
            button("X", x + 200, y, 20, () -> {
                MacroMod.engine.stop("macro apagada");
                data.macros.remove(macro);
                data.save();
                clearAndInit();
            });
        }

        int y = 56 + PER_PAGE * 22 + 4;
        button("<", x, y, 20, () -> { page--; clearAndInit(); });
        button(MacroMod.engine.isPlaying() ? "Desligar (J)" : "Ligar (J)", x + 25, y, 170, () -> {
            close();
            MacroMod.engine.toggle();
        });
        button(">", x + 200, y, 20, () -> { page++; clearAndInit(); });

        button("Repetir: " + (data.repeats == 0 ? "sem parar" : data.repeats + "x"), x, y + 24, 108, () -> {
            data.repeats = switch (data.repeats) { case 0 -> 1; case 1 -> 10; case 10 -> 50; case 50 -> 100; default -> 0; };
            data.save();
            clearAndInit();
        });
        button("Espera: " + data.minDelay / 20.0 + "s", x + 112, y + 24, 108, () -> {
            data.minDelay = switch (data.minDelay) { case 5 -> 10; case 10 -> 20; case 20 -> 40; default -> 5; };
            data.save();
            clearAndInit();
        });
    }

    private void button(String text, int x, int y, int w, Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(text), b -> action.run()).dimensions(x, y, w, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, 0xFFFFFF);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
