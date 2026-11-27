package boundaries;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class ConfigSafetyTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Test public void namespaceWideGeneratedExceptionRejected() throws Exception {
        Path root = temp.getRoot().toPath();
        Files.writeString(root.resolve("architecture.properties"),
                "basePackage=app.ledger\ngeneratedSymbols=app.ledger\n");
        try { BoundaryCheck.check(root); fail("Expected fail-closed config error"); }
        catch (IOException e) { assertTrue(e.getMessage().contains("generatedSymbols")); }
    }
    @Test public void sourceModuleSymlinkCannotHideSources() throws Exception {
        Path root = temp.getRoot().toPath();
        Files.writeString(root.resolve("architecture.properties"), "basePackage=app.ledger\n");
        Files.createDirectories(root.resolve("actual/src/main/java"));
        Files.createSymbolicLink(root.resolve("disguised-module"), root.resolve("actual"));
        try { BoundaryCheck.check(root); fail("Expected symlink rejection"); }
        catch (IOException e) { assertTrue(e.getMessage().contains("Symlink")); }
    }
    @Test public void extraRootCannotEscapeRepository() throws Exception {
        Path root = temp.getRoot().toPath();
        Files.writeString(root.resolve("architecture.properties"),
                "basePackage=app.ledger\nextraSourceRoots=../outside\n");
        try { BoundaryCheck.check(root); fail("Expected extra root rejection"); }
        catch (IOException e) { assertTrue(e.getMessage().contains("extraSourceRoots")); }
    }
}
