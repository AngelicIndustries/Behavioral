package industries.angelic.behavioral.entity.tune;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import industries.angelic.behavioral.Behavioral;
import industries.angelic.behavioral.core.tune.Param;
import industries.angelic.behavioral.core.tune.Tuning;

/**
 * Reads tuning overrides from {@code config/behavioral/<mod>/<mob>.json}, a flat object of parameter names to
 * numbers, and writes {@code <mob>.defaults.json} next to it listing every parameter with its default, range and
 * unit. Missing files mean defaults.
 */
public final class TuningFiles {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting()
        .create();

    private TuningFiles() {}

    /**
     * Applies every tuning's file.
     *
     * @return one line per file applied and per problem, for the log or a command's sender
     */
    public static List<String> loadAll(File configDir) {
        List<String> report = new ArrayList<>();
        for (Tuning tuning : Tuning.all()) {
            File dir = new File(configDir, "behavioral/" + tuning.mod());
            File file = new File(dir, tuning.mob() + ".json");
            try {
                writeDefaults(new File(dir, tuning.mob() + ".defaults.json"), tuning);
            } catch (IOException e) {
                report.add("couldn't write the defaults of " + tuning.id() + ": " + e.getMessage());
            }
            if (!file.isFile()) {
                tuning.reset();
                continue;
            }
            Map<String, Object> values;
            try {
                values = read(file);
            } catch (IOException | RuntimeException e) {
                tuning.reset();
                report.add(file.getPath() + " isn't valid JSON, using the defaults: " + e.getMessage());
                continue;
            }
            List<String> problems = tuning.apply(values);
            report.add(
                "tuned " + tuning.id()
                    + " from "
                    + file.getName()
                    + ": "
                    + (values.size() - problems.size())
                    + " of "
                    + values.size()
                    + " values taken");
            for (String problem : problems) {
                report.add("  " + tuning.id() + ": " + problem);
            }
        }
        for (String line : report) {
            Behavioral.LOG.info("[tuning] {}", line);
        }
        return report;
    }

    private static Map<String, Object> read(File file) throws IOException {
        Map<String, Object> values = new LinkedHashMap<>();
        try (Reader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
            JsonObject object = new JsonParser().parse(reader)
                .getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
                JsonElement value = entry.getValue();
                boolean number = value.isJsonPrimitive() && value.getAsJsonPrimitive()
                    .isNumber();
                values.put(entry.getKey(), number ? value.getAsDouble() : value.toString());
            }
        }
        return values;
    }

    private static void writeDefaults(File file, Tuning tuning) throws IOException {
        Map<String, Map<String, Object>> defaults = new LinkedHashMap<>();
        for (Param param : tuning.params()) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("default", param.isInteger() ? (Object) (long) param.defaultValue() : param.defaultValue());
            entry.put("min", param.isInteger() ? (Object) (long) param.min() : param.min());
            entry.put("max", param.isInteger() ? (Object) (long) param.max() : param.max());
            entry.put("unit", param.unit());
            defaults.put(param.name(), entry);
        }
        Files.createDirectories(
            file.getParentFile()
                .toPath());
        try (Writer writer = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8)) {
            GSON.toJson(defaults, writer);
        }
    }
}
