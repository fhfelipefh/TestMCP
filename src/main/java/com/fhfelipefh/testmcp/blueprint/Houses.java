package com.fhfelipefh.testmcp.blueprint;

import java.nio.file.Path;
import java.nio.file.Files;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Houses {

    public static final String PREFIX = "casa_";

    public enum Action {
        LIST, CAPTURE, DELETE, RENAME
    }

    public record Request(Action action, String name, String extra) {
    }

    private static final String TRASH = "apagadas";
    private static final String HOUSE = " (?:(?:a|the|la) )?(?:(?:minha|my|mi) )?(?:casa|house) ";

    private static final Pattern DELETE = Pattern.compile(
            "(?:apague|apaga|apagar|exclua|excluir|delete|deletar|remova|remove|borra|borrar|elimina|eliminar)"
            + HOUSE + "([a-z0-9][a-z0-9 _-]{0,29})");

    private static final Pattern RENAME = Pattern.compile(
            "(?:renomeie|renomeia|renomear|rename|renombra|renombrar)" + HOUSE
            + "([a-z0-9][a-z0-9 _-]{0,29}?) (?:para|to|como|as|a) ([a-z0-9][a-z0-9 _-]{0,29})");

    private static final Pattern LIST = Pattern.compile(
            "(?:(?:liste|lista|listar|mostre|mostra|ver|list|show|muestra) )?(?:(?:as|a lista de|lista de|la lista de|list of|las|the|"
            + "my|minhas|mis|todas as|all) )*(?:casas|houses)(?: (?:salvas|armazenadas|guardadas|saved))?|"
            + "(?:quais|que|which|cuales)(?: sao| son| are)?(?: as| las| the)?(?: minhas| mis| my)? "
            + "(?:casas|houses)(?: .*)?");

    private static final Pattern CAPTURE = Pattern.compile(
            "(?:gere|gera|crie|cria|faca|faz|copie|copia|salve|salva|guarde|guarda|make|create|generate|save|copy|"
            + "genera|crea) (?:(?:um|uma|a|an|un) )?(?:(?:schematic|esquema|projeto|blueprint|copia) "
            + "(?:da|de|do|of) )?(?:(?:a|o|the|la) )?(?:(?:esta|essa|this|minha|meu|my|mi) )?"
            + "(?:casa|construcao|house|building|construccion)"
            + "(?: (?:chamada|como|com o nome|de nome|named|called|as|llamada) ([a-z0-9 _-]{1,30}?))?"
            + "(?:,? (?:e|and|y) (?:re)?(?:construa|construir|constroi|build|rebuild|construye|reconstrua|reconstruya)"
            + "(?: (?:uma |a )?(?:igual|identica|the same))?(.*))?");

    private Houses() {
    }

    public static Optional<Request> parse(String said) {
        String text = Anchor.plain(said);
        if (LIST.matcher(text).matches()) {
            return Optional.of(new Request(Action.LIST, "", ""));
        }
        Matcher delete = DELETE.matcher(text);
        if (delete.matches()) {
            return Optional.of(new Request(Action.DELETE, delete.group(1), ""));
        }
        Matcher rename = RENAME.matcher(text);
        if (rename.matches()) {
            return Optional.of(new Request(Action.RENAME, rename.group(1), rename.group(2)));
        }
        Matcher capture = CAPTURE.matcher(text);
        if (!capture.matches()) {
            return Optional.empty();
        }
        String name = capture.group(1) == null ? "" : capture.group(1);
        String where = capture.group(2) == null ? "" : capture.group(2).strip();
        return Optional.of(new Request(Action.CAPTURE, name, where));
    }

    public static String file(String name, List<String> existing) {
        String slug = Anchor.plain(name).replaceAll("[^a-z0-9-]+", "_").replaceAll("^_+|_+$", "");
        if (slug.startsWith(PREFIX)) {
            slug = slug.substring(PREFIX.length());
        }
        if (!slug.isEmpty()) {
            return PREFIX + slug.substring(0, Math.min(slug.length(), 30));
        }
        int number = 1;
        while (existing.contains(PREFIX + number + ".litematic")) {
            number++;
        }
        return PREFIX + number;
    }

    public static List<String> names(List<String> files) {
        return files.stream().filter(file -> file.startsWith(PREFIX) && file.endsWith(".litematic"))
                .map(file -> file.substring(PREFIX.length(), file.lastIndexOf('.'))).toList();
    }

    public static boolean delete(Path folder, String name) throws IOException {
        Path house = path(folder, name);
        if (!Files.exists(house)) {
            return false;
        }
        Path trash = Files.createDirectories(folder.resolve(TRASH));
        Files.move(house, trash.resolve(System.currentTimeMillis() + "_" + house.getFileName()));
        return true;
    }

    public static boolean rename(Path folder, String from, String to) throws IOException {
        Path source = path(folder, from);
        Path target = path(folder, to);
        if (!Files.exists(source) || Files.exists(target)) {
            return false;
        }
        Files.move(source, target);
        return true;
    }

    private static Path path(Path folder, String name) {
        if (name.isBlank()) {
            throw new IllegalArgumentException("Say which house");
        }
        return folder.resolve(file(name, List.of()) + ".litematic");
    }
}
