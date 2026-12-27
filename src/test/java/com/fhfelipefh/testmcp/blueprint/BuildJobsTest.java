package com.fhfelipefh.testmcp.blueprint;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BuildJobsTest {

    @Test
    void jobSurvivesARestartUntilItIsFinished(@TempDir Path folder) {
        Path file = folder.resolve("builds.json");
        BuildJobs.Job job = new BuildJobs.Job("house.litematic", 1, -60, 3, 2);
        new BuildJobs(file).put("world", job);
        assertEquals(job, new BuildJobs(file).get("world").orElseThrow());
        new BuildJobs(file).remove("world");
        assertTrue(new BuildJobs(file).get("world").isEmpty());
    }
}
