package org.jenkinsci.plugins.cloudstats;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;

import hudson.util.XStream2;
import java.io.PrintStream;
import org.jenkinsci.plugins.cloudstats.PhaseExecutionAttachment.LogAttachment;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.Issue;

@Issue("JENKINS-43788")
class LogAttachmentTest {

    private static final String NL = System.lineSeparator();

    private final int defaultMax = LogAttachment.MAX_CHARS;

    @AfterEach
    void restoreLimit() {
        LogAttachment.MAX_CHARS = defaultMax;
    }

    @Test
    void collectsListenerOutput() {
        LogAttachment log = new LogAttachment("Provisioning log");
        PrintStream out = log.getListener().getLogger();
        out.println("creating instance");
        out.println("waiting for SSH ✓");
        out.print("no newline yet");
        out.flush();

        assertEquals("creating instance" + NL + "waiting for SSH ✓" + NL + "no newline yet", log.getText());
        assertEquals("log", log.getUrlName());
        assertEquals(ProvisioningActivity.Status.OK, log.getStatus());
    }

    @Test
    void keepsOnlyTheTail() {
        LogAttachment.MAX_CHARS = 10;
        LogAttachment log = new LogAttachment("Provisioning log");
        log.append("0123456789");
        assertEquals("0123456789", log.getText());

        log.append("abc");
        assertThat(log.getText(), startsWith("[earlier output was dropped]\n"));
        assertThat(log.getText(), endsWith("3456789abc"));
    }

    @Test
    void survivesSerialization() {
        LogAttachment log = new LogAttachment("Provisioning log");
        log.getListener().getLogger().println("hello");

        XStream2 xs = new XStream2();
        LogAttachment copy = (LogAttachment) xs.fromXML(xs.toXML(log));

        assertEquals("hello" + NL, copy.getText());
        assertEquals("Provisioning log", copy.getTitle());
        copy.getListener().getLogger().println("again");
        assertEquals("hello" + NL + "again" + NL, copy.getText());
    }
}
