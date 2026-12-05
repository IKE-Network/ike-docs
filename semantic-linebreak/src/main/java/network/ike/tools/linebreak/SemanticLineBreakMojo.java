package network.ike.tools.linebreak;

import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Puts the prose of AsciiDoc files in the one form of semantic line breaks (design-2026-12-04-semantic-line-breaks).
 *
 * <p>Run by hand on a file or a folder, or in a documentation build, where it puts any passage that is not in the
 * form into it and carries on (KEC, 2026-12-04: "don't stop, just fix"). In a repository that has not yet been put
 * in the form, {@code dryRun} reports how many passages are not in it and writes nothing. A second run changes
 * nothing, and Asciidoctor renders each file the same before and after.
 *
 * <pre>{@code
 * mvn slb:reformat -Dfile=src/docs/asciidoc/my-doc.adoc -DdryRun=true
 * mvn slb:reformat -Dfile=src/docs/asciidoc/
 * }</pre>
 *
 * @since 89
 */
@Mojo(name = "reformat", defaultPhase = LifecyclePhase.PROCESS_SOURCES, threadSafe = true)
public class SemanticLineBreakMojo extends AbstractMojo {

    /** A file or a folder; a folder is walked for {@code *.adoc} files, skipping {@code target} folders. */
    @Parameter(property = "file", defaultValue = "${project.basedir}/src/docs/asciidoc")
    File file;

    /** For a single file: write the result here, and leave the file as it is. */
    @Parameter(property = "outputFile")
    File outputFile;

    /** Write nothing: report what would change. */
    @Parameter(property = "dryRun", defaultValue = "false")
    boolean dryRun;

    /** Report each passage that changes. */
    @Parameter(property = "verbose", defaultValue = "false")
    boolean verbose;

    /** Skip the goal. */
    @Parameter(property = "slb.skip", defaultValue = "false")
    boolean skip;

    /** Creates this goal instance. */
    public SemanticLineBreakMojo() {
    }

    @Override
    public void execute() throws MojoExecutionException {
        if (skip) {
            getLog().debug("slb:reformat skipped");
            return;
        }
        Path input = file.toPath();
        if (!Files.exists(input)) {
            getLog().debug("slb:reformat: no " + input);
            return;
        }
        List<Path> files = new ArrayList<>();
        try {
            if (Files.isDirectory(input)) {
                SemanticLineBreaker.collectAdocFiles(input, files);
            } else {
                files.add(input);
            }
        } catch (IOException e) {
            throw new MojoExecutionException("Could not read " + input, e);
        }
        if (files.isEmpty()) {
            getLog().debug("slb:reformat: no .adoc files in " + input);
            return;
        }
        SemanticLineBreaker breaker = new SemanticLineBreaker();
        breaker.setDryRun(dryRun);
        breaker.setVerbose(verbose);
        if (outputFile != null) {
            if (files.size() != 1) {
                throw new MojoExecutionException("outputFile is for one input file, not " + files.size());
            }
            breaker.setOutput(outputFile.toPath());
        }
        breaker.setOut(getLog()::info);
        try {
            breaker.run(files);
        } catch (IOException e) {
            throw new MojoExecutionException("Could not put the prose of " + input + " in the form", e);
        }
    }
}
