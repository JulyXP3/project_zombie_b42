package modcore.agent;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** 启动路径不做安装所有权校验：用户改启动文件、部署目录里多出文件都不应挡住启动。 */
class LaunchOwnershipTest {
    @Test
    void editedLaunchFileAndUnknownDeploymentFileDoNotBlockStartup() throws Exception {
        var f = ThreeFileDeploymentTest.fixture();
        var install = ThreeFileDeploymentTest.run(f, "--install-agent", "--yes");
        assertEquals(0, install.exit(), install.output());
        Path deployment = f.home().resolve("Zomboid/modcore-agent");
        Files.writeString(deployment.resolve("installation.properties"), "deliberately unreadable ownership record\n");
        Files.writeString(deployment.resolve("unknown.jar"), "user supplied");
        Path batch = f.game().resolve("ProjectZomboid64.bat");
        Files.writeString(batch, Files.readString(batch).replace("3072", "16g"));

        Path log = f.root().resolve("coordinator.log");
        ProcessBuilder builder = new ProcessBuilder(List.of(Path.of(System.getProperty("java.home"), "bin/java.exe").toString(),
                "-cp", deployment.resolve("coordinator.jar").toString(), "modcore.attach.LaunchCoordinator",
                "--game-dir", f.game().toString(), "--user-home", f.home().toString(),
                "--java", Path.of(System.getProperty("java.home"), "bin/java.exe").toString(), "--",
                "-cp", "./;projectzomboid.jar", "zombie.gameStates.MainScreenState"))
                .directory(f.game().toFile()).redirectErrorStream(true).redirectOutput(log.toFile());
        builder.environment().put("MODCORE_VERIFY_ONLY", "1");
        Process process = builder.start();
        assertTrue(process.waitFor(120, TimeUnit.SECONDS), "coordinator did not finish: " + Files.readString(log));
        String output = Files.readString(log);
        assertFalse(output.contains("ownership mismatch"), "an edited launch file must not be rejected: " + output);
        assertTrue(Files.isDirectory(f.home().resolve("Zomboid/modcore-sessions")),
                "the target must actually be created: " + output);
        assertEquals("user supplied", Files.readString(deployment.resolve("unknown.jar")));
    }
}
