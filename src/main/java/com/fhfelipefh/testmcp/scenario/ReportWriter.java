package com.fhfelipefh.testmcp.scenario;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

public final class ReportWriter {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private ReportWriter() {
    }

    public static void write(Path directory, ScenarioReport report) {
        try {
            Files.createDirectories(directory);
            Files.writeString(directory.resolve("report.json"), GSON.toJson(report));
            Files.writeString(directory.resolve("junit.xml"), junit(report));
            Files.writeString(directory.resolve("report.html"), html(report));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    public static String junit(ScenarioReport report) {
        StringBuilder xml = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
        long failures = report.steps().stream().filter(step -> !step.passed()).count();
        xml.append("<testsuite name=\"").append(escape(report.scenario()))
                .append("\" tests=\"").append(report.steps().size())
                .append("\" failures=\"").append(failures).append("\">");
        for (StepResult step : report.steps()) {
            xml.append("<testcase classname=\"").append(escape(report.scenario()))
                    .append("\" name=\"").append(step.index()).append('-').append(step.kind())
                    .append("\" time=\"").append(String.format(Locale.ROOT, "%.2f", step.ticks() / 20.0)).append("\">");
            if (!step.passed()) {
                xml.append("<failure message=\"").append(escape(step.message())).append("\"/>");
            }
            xml.append("</testcase>");
        }
        return xml.append("</testsuite>").toString();
    }

    public static String html(ScenarioReport report) {
        StringBuilder page = new StringBuilder("<!doctype html><meta charset=\"utf-8\"><title>TestMCP ");
        page.append(escape(report.scenario())).append("</title><style>body{font-family:sans-serif;margin:2em}")
                .append("td,th{border:1px solid #999;padding:4px 8px}img{max-width:480px}")
                .append(".fail{color:#b00}.pass{color:#070}</style>");
        page.append("<h1>").append(escape(report.scenario())).append("</h1><h2 class=\"")
                .append(report.passed() ? "pass\">PASSOU / PASSED" : "fail\">FALHOU / FAILED").append("</h2>");
        page.append("<p>").append(escape(report.description())).append("</p><p>seed ").append(report.seed())
                .append(String.format(Locale.ROOT, " · FPS %.1f · tick %.2f ms · %d ticks",
                        report.averageFps(), report.averageTickMillis(), report.totalTicks()))
                .append("</p>");
        report.regressions().forEach(item -> page.append("<p class=\"fail\">").append(escape(item)).append("</p>"));
        page.append("<table><tr><th>#</th><th>step</th><th>result</th><th>message</th><th>screenshot</th></tr>");
        for (StepResult step : report.steps()) {
            page.append("<tr class=\"").append(step.passed() ? "pass" : "fail").append("\"><td>")
                    .append(step.index()).append("</td><td>").append(step.kind()).append("</td><td>")
                    .append(step.passed() ? "ok" : "fail").append("</td><td>").append(escape(step.message()))
                    .append("</td><td>");
            if (step.screenshot() != null) {
                page.append("<img src=\"").append(escape(step.screenshot())).append("\">");
            }
            page.append("</td></tr>");
        }
        page.append("</table>");
        if (!report.logExcerpt().isEmpty()) {
            page.append("<h3>log</h3><pre>");
            report.logExcerpt().forEach(line -> page.append(escape(line)).append(System.lineSeparator()));
            page.append("</pre>");
        }
        return page.toString();
    }

    static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
