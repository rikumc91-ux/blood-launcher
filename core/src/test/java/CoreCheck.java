import com.bloodlauncher.core.Downloader;
import com.bloodlauncher.core.VersionCatalog;
import com.bloodlauncher.core.VersionPlan;
import com.sun.net.httpserver.HttpServer;
import java.io.File;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.util.List;

/** Dependency-free checks: run the main method. */
public class CoreCheck {
    static void check(boolean ok, String name) {
        if (!ok) throw new AssertionError(name);
        System.out.println("PASS " + name);
    }

    static boolean fails(VersionPlan.Artifact a, File root) {
        try {
            Downloader.fetch(a, root);
            return false;
        } catch (IOException e) {
            return true;
        }
    }

    public static void main(String[] args) throws Exception {
        List<VersionCatalog.Version> versions = VersionCatalog.parse(
                "{\"versions\":[{\"id\":\"1.21.11\",\"type\":\"release\",\"url\":\"u\",\"sha1\":\"s\"}]}");
        check(versions.size() == 1 && versions.get(0).id.equals("1.21.11"), "manifest parse");

        String file = "{\"url\":\"u\",\"sha1\":\"s\",\"size\":1,\"path\":";
        String json = "{\"downloads\":{\"client\":{\"url\":\"u\",\"sha1\":\"s\",\"size\":1}},"
                + "\"libraries\":["
                + "{\"downloads\":{\"artifact\":" + file + "\"a/a.jar\"}}},"
                + "{\"rules\":[{\"action\":\"allow\",\"os\":{\"name\":\"osx\"}}],"
                + "\"downloads\":{\"artifact\":" + file + "\"b/mac.jar\"}}},"
                + "{\"downloads\":{\"artifact\":" + file + "\"c/c-natives-linux.jar\"}}}]}";
        List<VersionPlan.Artifact> plan = VersionPlan.parse("x", json);
        check(plan.size() == 2 && plan.get(1).path.equals("libraries/a/a.jar"),
                "rules and natives filtered");

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/f", exchange -> {
            byte[] body = "abc".getBytes();
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/f";
            String good = "a9993e364706816aba3e25717850c26c9cd0d89d";
            File root = Files.createTempDirectory("blood").toFile();
            VersionPlan.Artifact ok = new VersionPlan.Artifact("d/ok.bin", url, good, 3);
            check(Downloader.fetch(ok, root), "download verified");
            check(!Downloader.fetch(ok, root), "existing file skipped");
            check(fails(new VersionPlan.Artifact("bad.bin", url, "00", 3), root)
                    && !new File(root, "bad.bin").exists()
                    && !new File(root, "bad.bin.part").exists(), "bad checksum rejected");
            check(fails(new VersionPlan.Artifact("../escape.bin", url, good, 3), root),
                    "path traversal rejected");
        } finally {
            server.stop(0);
        }
    }
}
