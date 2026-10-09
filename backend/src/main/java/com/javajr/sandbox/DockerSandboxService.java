package com.javajr.sandbox;

import com.javajr.config.ExecutionProperties;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class DockerSandboxService implements SandboxService {

    private static final Logger log = LoggerFactory.getLogger(DockerSandboxService.class);

    /** Container names look like javajr-<creation epoch seconds>-<execution id>. */
    private static final Pattern SANDBOX_NAME = Pattern.compile("^javajr-(\\d+)-([A-Za-z0-9]+)$");

    private final ExecutionProperties props;
    private final CommandRunner commands;

    public DockerSandboxService(ExecutionProperties props, CommandRunner commands) {
        this.props = props;
        this.commands = commands;
    }

    @Override
    public Sandbox create(String executionId) {
        String name = DockerCommands.containerName(executionId, Instant.now().getEpochSecond());
        CommandResult result = commands.run(DockerCommands.run(props, name), Duration.ofSeconds(60), null);
        if (result.timedOut() || result.exitCode() != 0) {
            // Details stay in the server log; clients only get a generic message.
            log.error("sandbox start failed container={} exit={} stderr={}", name, result.exitCode(), result.stderr().trim());
            throw new SandboxException("Could not start the sandbox container");
        }
        return new DockerSandbox(name, props, commands);
    }

    /**
     * Removes sandboxes that belong to no active execution. A container is only removed once it is
     * older than the longest legitimate run, so cleanup can never hit another instance's live run.
     */
    @Override
    public void cleanupOrphans(Set<String> activeExecutionIds) {
        CommandResult listing = commands.run(
                DockerCommands.listSandboxNames(props.dockerBinary()), Duration.ofSeconds(15), null);
        if (listing.timedOut() || listing.exitCode() != 0) {
            log.debug("could not list sandboxes: {}", listing.stderr().trim());
            return;
        }

        long now = Instant.now().getEpochSecond();
        long graceSeconds = (props.compileTimeoutMs() + props.timeoutMs()) / 1000 + 60;
        List<String> names = listing.stdout().lines().map(String::trim).filter(s -> !s.isEmpty()).toList();

        for (String name : names) {
            Matcher matcher = SANDBOX_NAME.matcher(name);
            if (!matcher.matches() || activeExecutionIds.contains(matcher.group(2))) {
                continue;
            }
            long created;
            try {
                created = Long.parseLong(matcher.group(1));
            } catch (NumberFormatException e) {
                continue;
            }
            if (now - created < graceSeconds) {
                continue;
            }
            log.warn("removing orphaned sandbox container={}", name);
            commands.run(DockerCommands.remove(props.dockerBinary(), name), Duration.ofSeconds(15), null);
        }
    }
}