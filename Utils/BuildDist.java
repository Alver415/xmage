import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Builds XMage from this checkout into a folder you can play from: the client, the server and the gateway, laid out
 * as XMage's launcher installs a release, with the launcher beside them when its checkout is found.
 * <pre>
 * java Utils/BuildDist.java [options]        (JDK 11 or later; Maven on the PATH)
 *
 *   --tests            run XMage's tests during the build (all of them: slow)
 *   --tests=A,B        run only these test classes (Surefire's -Dtest patterns)
 *   --out DIR          where to lay it out (default: deploy/dist)
 *   --launcher DIR     the launcher's checkout (default: ../xmage-launcher, skipped when absent)
 *   --no-launcher      leave the launcher out
 *   --offline          run Maven offline (-o)
 *   --clean            mvn clean first
 * </pre>
 * Result, in DIR:
 * <pre>
 *   XMageLauncher-x.y.z.jar        java -jar it: launch client, server (with the gateway when set), or both
 *   xmage/mage-client/             startClient.*
 *   xmage/mage-server/             startServer.*
 *   xmage/mage-gateway/            startGateway.* (with no --server: starts ../mage-server and the gateway)
 *   installed.properties           the launcher's settings: system Java, this build's version
 *   config.json                    the launcher's "home" for this build, so it never offers to replace it
 * </pre>
 * Rebuilding into the same folder keeps the card databases, images, logs, saved games and the launcher's settings.
 */
public final class BuildDist {

    private static final String[] APPS = {"Mage.Client:mage-client", "Mage.Server:mage-server", "Mage.Gateway:mage-gateway"};
    // what XMage's launcher keeps when it updates an install, plus the card databases (rebuilt only when outdated)
    private static final Set<String> KEPT = new HashSet<>(Arrays.asList("db", "images", "gameLogs", "saved", "backgrounds"));

    private BuildDist() {
    }

    public static void main(String[] args) throws Exception {
        Path root = Paths.get("").toAbsolutePath();
        if (!Files.exists(root.resolve("Mage.Server/pom.xml"))) {
            root = root.getParent();
        }
        if (root == null || !Files.exists(root.resolve("Mage.Server/pom.xml"))) {
            fail("run it from the XMage checkout: java Utils/BuildDist.java");
        }
        String tests = null;
        boolean offline = false;
        boolean clean = false;
        Path out = root.resolve("deploy/dist");
        Path launcher = root.resolveSibling("xmage-launcher");
        boolean launcherWanted = true;
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if (arg.equals("--tests")) {
                tests = "";
            } else if (arg.startsWith("--tests=")) {
                tests = arg.substring("--tests=".length());
            } else if (arg.equals("--out") && i + 1 < args.length) {
                out = Paths.get(args[++i]).toAbsolutePath();
            } else if (arg.equals("--launcher") && i + 1 < args.length) {
                launcher = Paths.get(args[++i]).toAbsolutePath();
            } else if (arg.equals("--no-launcher")) {
                launcherWanted = false;
            } else if (arg.equals("--offline")) {
                offline = true;
            } else if (arg.equals("--clean")) {
                clean = true;
            } else {
                fail("unknown option " + arg + " (see the comment at the top of Utils/BuildDist.java)");
            }
        }

        // a running client, server or gateway holds its jars open (Windows refuses to delete them): say so now rather
        // than fail with the install half replaced
        requireNotRunning(out);

        // 1. build and install every module, with or without tests
        List<String> build = new ArrayList<>();
        if (clean) {
            build.add("clean");
        }
        build.add("install");
        if (tests == null) {
            build.add("-DskipTests");
        } else if (!tests.isEmpty()) {
            build.add("-Dtest=" + tests);
            build.add("-Dsurefire.failIfNoSpecifiedTests=false");
        }
        maven(root, offline, build);

        // 2. each app's distribution zip
        List<String> packaging = new ArrayList<>(Arrays.asList("-pl", "Mage.Client,Mage.Server,Mage.Gateway",
                "package", "assembly:single", "-DskipTests"));
        maven(root, offline, packaging);

        // 3. lay out the apps as the launcher installs them
        requireNotRunning(out);
        Path xmage = out.resolve("xmage");
        for (String app : APPS) {
            String[] parts = app.split(":");
            Path zip = root.resolve(parts[0]).resolve("target").resolve(parts[1] + ".zip");
            Path folder = xmage.resolve(parts[1]);
            clear(folder);
            unzip(zip, folder);
            System.out.println("Laid out " + out.relativize(folder));
        }

        // 4. the launcher, told that this build is the one installed
        String version = version(root) + "-local (" + new SimpleDateFormat("yyyy-MM-dd HH-mm").format(new Date()) + ")";
        String launcherVersion = "";
        if (launcherWanted && Files.exists(launcher.resolve("pom.xml"))) {
            // compile and assemble only: the launcher's later packaging steps build native installers
            maven(launcher, offline, Arrays.asList("compile", "assembly:single"));
            Path jar = newest(launcher.resolve("target"), "XMageLauncher-.*\\.jar");
            Matcher matcher = Pattern.compile("XMageLauncher-(.*)\\.jar").matcher(jar.getFileName().toString());
            launcherVersion = matcher.matches() ? matcher.group(1) : "";
            try (Stream<Path> old = Files.list(out)) {
                for (Path file : (Iterable<Path>) old::iterator) {
                    if (file.getFileName().toString().matches("XMageLauncher-.*\\.jar")) {
                        Files.delete(file);
                    }
                }
            }
            Files.copy(jar, out.resolve(jar.getFileName()), StandardCopyOption.REPLACE_EXISTING);
            System.out.println("Laid out " + jar.getFileName());
        } else if (launcherWanted) {
            System.out.println("No launcher checkout at " + launcher + "; run the apps with their start scripts.");
        }
        writeLauncherSettings(out, version, launcherVersion);

        System.out.println();
        System.out.println("XMage " + version + " is in " + out);
        if (!launcherVersion.isEmpty()) {
            System.out.println("  java -jar " + out.resolve("XMageLauncher-" + launcherVersion + ".jar"));
        }
        System.out.println("  or " + xmage.resolve("mage-gateway") + File.separator + "startGateway (server and gateway)");
    }

    /**
     * The launcher reads XMAGE_HOME/config.json to learn the newest release; pointing its home at this folder, with
     * this build's version on both sides, keeps it from offering to download a release over this build.
     */
    private static void writeLauncherSettings(Path out, String version, String launcherVersion) throws IOException {
        String javaVersion = "system";
        String config = "{\n"
                + "  \"java\": {\"version\": \"" + javaVersion + "\", \"location\": \"\"},\n"
                + "  \"XMage\": {\n"
                + "    \"version\": \"" + version + "\",\n"
                + "    \"location\": \"\", \"locations\": [], \"full\": \"\", \"torrent\": \"\", \"images\": \"\",\n"
                + "    \"Launcher\": {\"version\": \"" + launcherVersion + "\", \"location\": \"\"}\n"
                + "  }\n"
                + "}\n";
        Files.write(out.resolve("config.json"), config.getBytes(StandardCharsets.UTF_8));

        Path file = out.resolve("installed.properties");
        Properties settings = new Properties();
        if (Files.exists(file)) {
            try (Reader in = Files.newBufferedReader(file, StandardCharsets.ISO_8859_1)) {
                settings.load(in);
            }
        }
        settings.setProperty("java.usesystem", "true");
        settings.setProperty("java.version", javaVersion);
        settings.setProperty("xmage.version", version);
        settings.setProperty("xmage.home", out.toUri().toString().replaceAll("/$", ""));
        try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.ISO_8859_1)) {
            settings.store(writer, "---XMage Properties---");
        }
    }

    private static String version(Path root) throws IOException {
        String pom = new String(Files.readAllBytes(root.resolve("pom.xml")), StandardCharsets.UTF_8);
        Matcher matcher = Pattern.compile("<artifactId>mage-root</artifactId>\\s*<version>([^<]+)</version>").matcher(pom);
        return matcher.find() ? matcher.group(1) : "unknown";
    }

    private static void maven(Path dir, boolean offline, List<String> goals) throws IOException, InterruptedException {
        List<String> command = new ArrayList<>();
        if (System.getProperty("os.name").toLowerCase().contains("win")) {
            command.addAll(Arrays.asList("cmd", "/c", "mvn"));
        } else {
            command.add("mvn");
        }
        if (offline) {
            command.add("-o");
        }
        command.addAll(goals);
        System.out.println("> " + String.join(" ", command.subList(command.indexOf("mvn"), command.size())) + "   (in " + dir + ")");
        int status = new ProcessBuilder(command).directory(dir.toFile()).inheritIO().start().waitFor();
        if (status != 0) {
            fail("Maven failed (exit " + status + ")");
        }
    }

    /**
     * Fails when an app of the install in [out] is running from it. A folder holding an open file can't be renamed on
     * Windows, so each app folder is renamed away and back; elsewhere replacing files under a running app is allowed.
     */
    private static void requireNotRunning(Path out) throws IOException {
        for (String app : APPS) {
            Path folder = out.resolve("xmage").resolve(app.split(":")[1]);
            if (!Files.isDirectory(folder)) {
                continue;
            }
            Path aside = folder.resolveSibling(folder.getFileName() + ".in-use-check");
            try {
                Files.move(folder, aside);
            } catch (IOException e) {
                fail(out.relativize(folder) + " is in use: stop the XMage client, server or gateway running from "
                        + out + " first");
            }
            Files.move(aside, folder);
        }
    }

    /**
     * Empties [folder] except what an update keeps (card databases, images, logs, saved games)
     */
    private static void clear(Path folder) throws IOException {
        if (!Files.exists(folder)) {
            return;
        }
        try (Stream<Path> files = Files.list(folder)) {
            for (Path file : (Iterable<Path>) files::iterator) {
                String name = file.getFileName().toString();
                if (KEPT.contains(name) || name.endsWith(".log") || name.endsWith(".dck")) {
                    continue;
                }
                try (Stream<Path> tree = Files.walk(file)) {
                    for (Path path : (Iterable<Path>) tree.sorted(Comparator.reverseOrder())::iterator) {
                        Files.delete(path);
                    }
                }
            }
        }
    }

    private static void unzip(Path zip, Path folder) throws IOException {
        if (!Files.exists(zip)) {
            fail("no " + zip);
        }
        Files.createDirectories(folder);
        try (ZipInputStream in = new ZipInputStream(Files.newInputStream(zip))) {
            for (ZipEntry entry; (entry = in.getNextEntry()) != null; ) {
                Path target = folder.resolve(entry.getName()).normalize();
                if (!target.startsWith(folder)) {
                    fail("unsafe path in " + zip + ": " + entry.getName());
                }
                if (entry.isDirectory()) {
                    Files.createDirectories(target);
                    continue;
                }
                Files.createDirectories(target.getParent());
                try (OutputStream file = Files.newOutputStream(target)) {
                    copy(in, file);
                }
                String name = target.getFileName().toString();
                if (name.endsWith(".sh") || name.endsWith(".command")) {
                    try {
                        Files.setPosixFilePermissions(target, PosixFilePermissions.fromString("rwxr-xr-x"));
                    } catch (UnsupportedOperationException e) {
                        // not a POSIX file system (Windows): nothing to mark
                    }
                }
            }
        }
    }

    private static void copy(InputStream in, OutputStream out) throws IOException {
        byte[] buffer = new byte[65536];
        for (int read; (read = in.read(buffer)) > 0; ) {
            out.write(buffer, 0, read);
        }
    }

    private static Path newest(Path dir, String pattern) throws IOException {
        try (Stream<Path> files = Files.list(dir)) {
            return files.filter(file -> file.getFileName().toString().matches(pattern))
                    .max(Comparator.comparingLong(file -> file.toFile().lastModified()))
                    .orElseThrow(() -> new IOException("nothing matching " + pattern + " in " + dir));
        }
    }

    private static void fail(String message) {
        System.err.println("BuildDist: " + message);
        System.exit(1);
    }
}
