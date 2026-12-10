package com.macro;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Salvo em config/macro.json */
public class Data {
    public Map<String, List<Step>> macros = new LinkedHashMap<>();
    public String selected = "";
    /** 0 = repetir até desligar */
    public int repeats = 0;
    /** Espera mínima entre passos (20 ticks = 1 segundo) */
    public int minDelay = 10;

    public static class Step {
        public String type;   // COMMAND, CHAT, ENTITY, BLOCK, CLICK, CLOSE
        public int delay;
        public String text;   // comando, mensagem, entidade ou item clicado
        public int slot, button;
        public String action;
        public boolean attack, container, inventory;
        public int[] pos;
        public String side;
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("macro.json");
    }

    public static Data load() {
        try {
            if (Files.exists(file())) {
                Data d = GSON.fromJson(Files.readString(file()), Data.class);
                if (d != null) return d;
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[macro] erro ao ler: " + e);
        }
        return new Data();
    }

    public List<Step> current() {
        return macros.getOrDefault(selected, new ArrayList<>());
    }

    public void save() {
        try {
            Files.writeString(file(), GSON.toJson(this));
        } catch (IOException e) {
            System.err.println("[macro] erro ao salvar: " + e);
        }
    }
}
