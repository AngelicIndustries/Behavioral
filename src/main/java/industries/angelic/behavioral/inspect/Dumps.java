package industries.angelic.behavioral.inspect;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

import net.minecraft.server.MinecraftServer;

import industries.angelic.behavioral.core.trace.TraceRecord;
import industries.angelic.behavioral.entity.Brain;

/** Writes a brain's recorded trace to {@code logs/behavioral/}. */
public final class Dumps {

    private Dumps() {}

    /**
     * @return the file written, or null if the brain wasn't recording yet; it records from now on, so dump again in
     *         a moment
     */
    public static File write(Brain<?> brain) throws IOException {
        List<TraceRecord> records = brain.records();
        if (records.isEmpty()) {
            brain.startRecording();
            return null;
        }
        File dir = MinecraftServer.getServer()
            .getFile("logs/behavioral");
        File file = new File(
            dir,
            brain.entity()
                .getClass()
                .getSimpleName() + "-"
                + brain.entity()
                    .getEntityId()
                + "-tick"
                + brain.agent()
                    .currentTick()
                + ".txt");
        StringBuilder text = new StringBuilder(brain.describe()).append("\npersisted memory: ")
            .append(brain.persistedMemory())
            .append('\n');
        for (TraceRecord record : records) {
            text.append('\n')
                .append(record)
                .append('\n');
        }
        Files.createDirectories(dir.toPath());
        Files.write(
            file.toPath(),
            text.toString()
                .getBytes(StandardCharsets.UTF_8));
        return file;
    }
}
