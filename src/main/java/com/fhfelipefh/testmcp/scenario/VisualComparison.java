package com.fhfelipefh.testmcp.scenario;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

public final class VisualComparison {

    private VisualComparison() {
    }

    public static Path write(Path reports, String first, String second) throws IOException {
        Path left = run(reports, first);
        Path right = run(reports, second);
        Set<String> images = new TreeSet<>();
        collect(left, images);
        collect(right, images);
        StringBuilder page = new StringBuilder("<!doctype html><meta charset=\"utf-8\"><title>TestMCP compare</title>")
                .append("<style>img{width:48vw}td{vertical-align:top}</style><table><tr><th>")
                .append(ReportWriter.escape(first)).append("</th><th>").append(ReportWriter.escape(second))
                .append("</th></tr>");
        for (String image : images) {
            page.append("<tr><td colspan=\"2\">").append(ReportWriter.escape(image)).append("</td></tr><tr>")
                    .append("<td><img src=\"").append(ReportWriter.escape(first + "/" + image)).append("\"></td>")
                    .append("<td><img src=\"").append(ReportWriter.escape(second + "/" + image)).append("\"></td></tr>");
        }
        Path target = reports.resolve("compare-" + first + "-" + second + ".html");
        Files.writeString(target, page.append("</table>").toString());
        return target;
    }

    private static Path run(Path reports, String name) {
        Path resolved = reports.resolve(name).normalize();
        if (!reports.normalize().equals(resolved.getParent()) || !Files.isDirectory(resolved)) {
            throw new IllegalArgumentException("Unknown run " + name);
        }
        return resolved;
    }

    private static void collect(Path directory, Set<String> images) throws IOException {
        try (Stream<Path> files = Files.list(directory)) {
            files.map(file -> file.getFileName().toString()).filter(name -> name.endsWith(".png")).forEach(images::add);
        }
    }
}
