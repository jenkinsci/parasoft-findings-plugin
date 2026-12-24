
package com.parasoft.findings.jenkins;

import com.parasoft.findings.jenkins.internal.rules.RuleDocumentationReader;
import com.parasoft.findings.jenkins.parser.ParasoftParser;
import com.parasoft.findings.jenkins.tool.ParasoftTableModel;
import com.parasoft.findings.jenkins.tool.ParasoftTableModel.ParasoftTableRow;
import com.parasoft.findings.jenkins.tool.ParasoftTool;
import com.parasoft.findings.jenkins.tool.ParasoftTool.Descriptor;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import edu.hm.hafner.analysis.Report;
import edu.hm.hafner.analysis.Severity;
import hudson.EnvVars;
import hudson.FilePath;
import hudson.model.FreeStyleBuild;
import hudson.model.TaskListener;
import io.jenkins.plugins.analysis.core.model.ReportScanningTool;
import io.jenkins.plugins.analysis.core.model.ReportScanningTool.ReportScanningToolDescriptor;
import io.jenkins.plugins.analysis.core.model.StaticAnalysisLabelProvider;
import io.jenkins.plugins.util.JenkinsFacade;
import io.jenkins.plugins.util.LogHandler;
import org.jenkins.ui.symbol.SymbolRequest;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import java.io.File;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.Set;

import static org.junit.Assert.*;

public class ParasoftToolTest
{
    private static final String REPORT_NAME = "jtest_10.6.0_static.xml";
    private static final String TOOL_NAME = "Parasoft Findings";
    private static final String RULE_ID = "BD.EXCEPT.NP";
    private static final String ANALYZER = "com.parasoft.jtest.flowanalyzer";
    private static final String RULE_CONTENT = "<html><body>Avoid NullPointerException</body></html>";

    @Rule
    public TemporaryFolder temporary = new TemporaryFolder();

    @Test
    public void scanReportTest()
            throws IOException, InterruptedException
    {
        File tempDir = FileUtil.getTempDir();
        HttpServer dtp = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        try {
            String dtpUrl = "http://127.0.0.1:" + dtp.getAddress().getPort();
            String docPath = "/grs/dtp/rulesdoc/PROPS.TENTRY.html";
            String ruleDocument = "<html><body>Documentation for PROPS.TENTRY</body></html>";
            dtp.createContext("/grs/api/v1.6/rules/doc", exchange -> {
                if (exchange.getRequestURI().getRawQuery().contains("requestToCheckDTPServerAvailable")) {
                    sendResponse(exchange, 404, "application/json", "{\"status\":404,"
                            + "\"message\":\"requestToCheckDTPServerAvailable\",\"moreInfoUrl\":\"\"}");
                } else {
                    sendResponse(exchange, 200, "application/json", "{\"ruleId\":\"PROPS.TENTRY\","
                            + "\"analyzerId\":\"com.parasoft.jtest.standards.checkers.prop\","
                            + "\"analyzerVersion\":\"10.7.4\",\"docsUrl\":\"" + dtpUrl + docPath + "\"}");
                }
            });
            dtp.createContext(docPath, exchange -> sendResponse(exchange, 200, "text/html", ruleDocument));
            dtp.start();
            Path settings = tempDir.toPath().resolve("settings.properties");
            Files.writeString(settings, "dtp.url=" + dtpUrl + "\n");
            FreeStyleBuild freeStyleBuild = Mockito.mock(FreeStyleBuild.class);
            Mockito.when(freeStyleBuild.getRootDir()).thenReturn(tempDir);
            Mockito.when(freeStyleBuild.getEnvironment(TaskListener.NULL))
                    .thenReturn(new EnvVars());
            LogHandler logger = Mockito.mock(LogHandler.class);

            ParasoftTool underTest = Mockito.spy(new UnderTest());
            underTest.setLocalSettingsPath(settings.toString());

            Mockito.doReturn(new Descriptor()).when((ReportScanningTool)underTest).getDescriptor();

            Report report = underTest.scan(freeStyleBuild,
                    new FilePath(new File("src/test/resources/xml")),
                    Charset.forName("UTF-8"), logger);

            Set<Severity> severieties = report.getSeverities();
            assertEquals(17, report.getSize());
            assertTrue(severieties.contains(Severity.WARNING_HIGH));
            assertTrue(severieties.contains(Severity.WARNING_NORMAL));
            assertFalse(severieties.contains(Severity.WARNING_LOW));
            Path docs = tempDir.toPath().resolve("parasoft-findings-rules");
            assertEquals(ruleDocument, Files.readString(docs.resolve("com.parasoft.jtest.standards.checkers.prop/PROPS.TENTRY.html")));
            assertFalse(Files.exists(docs.resolve("com.parasoft.jtest.flowanalyzer/BD.EXCEPT.NP.html")));
        } finally {
            dtp.stop(0);
            FileUtil.recursiveDelete(tempDir);
        }
    }

    private static void sendResponse(HttpExchange exchange, int status, String mediaType, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        try {
            exchange.getResponseHeaders().set("Content-Type", mediaType + "; charset=utf-8");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
        } finally {
            exchange.close();
        }
    }

    @Test
    public void labelProviderAndDescriptorTest() throws IOException, InterruptedException
    {
        File tempDir = FileUtil.getTempDir();
        try {
            String localSettingsPath = new File("src/test/resources/settings")
                    .getAbsolutePath() + "/settings.properties";
            FreeStyleBuild freeStyleBuild = Mockito.mock(FreeStyleBuild.class);
            Mockito.when(freeStyleBuild.getRootDir()).thenReturn(tempDir);
            LogHandler logger = Mockito.mock(LogHandler.class);
            Mockito.when(freeStyleBuild.getEnvironment(TaskListener.NULL))
                    .thenReturn(new EnvVars());

            ParasoftTool underTest = new UnderTest();
            underTest.setLocalSettingsPath(localSettingsPath);

            JenkinsFacade jenkinsFacade = Mockito.mock(JenkinsFacade.class);
            Mockito.when(jenkinsFacade.getDescriptorOrDie(ArgumentMatchers.any())).thenReturn(new Descriptor());
            underTest.setJenkinsFacade(jenkinsFacade);

            Report report = underTest.scan(freeStyleBuild,
                    new FilePath(new File("src/test/resources/xml")),
                    Charset.forName("UTF-8"), logger);

            ReportScanningToolDescriptor descriptor = new Descriptor();
            assertNotNull(descriptor);
            assertEquals("Parasoft Findings", descriptor.getName());
            assertEquals("https://www.parasoft.com/", descriptor.getUrl());
            assertEquals("**/report.xml", descriptor.getPattern());
            assertEquals("Parasoft Findings", descriptor.getDisplayName());
            assertEquals("parasoft-findings", descriptor.getId());

            StaticAnalysisLabelProvider labelProvider = descriptor.getLabelProvider();
            assertEquals("parasoft-findings", labelProvider.getId());
            assertEquals("/plugin/parasoft-findings/icons/parasofttest48.png", labelProvider.getLargeIconUrl());
            assertEquals("/plugin/parasoft-findings/icons/parasofttest24.png", labelProvider.getSmallIconUrl());

            Mockito.when(jenkinsFacade.getSymbol(ArgumentMatchers.any(SymbolRequest.class))).thenReturn("<svg>details-open-close-icon</svg>");
            ((ParasoftTool.LabelProvider) labelProvider).setJenkinsFacade(jenkinsFacade);

            ParasoftTableModel model = (ParasoftTableModel)labelProvider.getIssuesModel(freeStyleBuild, "parasoft-findings", report);
            assertEquals(9, model.getColumns().size());
            assertEquals("issues", model.getId());
            List<Object> rows = model.getRows();
            assertEquals(17, rows.size());
            for (Object object : rows) {
                assertTrue(object instanceof ParasoftTableRow);
            }
        } finally {
            FileUtil.recursiveDelete(tempDir);
        }
    }
    @Test
    public void scan_shouldResolveMultipleVariablesAndPropertiesFromLocalSettings() throws Exception
    {
        Path installation = temporary.newFolder("installation").toPath();
        Path docs = Files.createDirectories(installation.resolve("rules/docs/docs"));
        Files.writeString(docs.resolve(RULE_ID + ".html"), RULE_CONTENT);

        FilePath workspace = new FilePath(temporary.newFolder("workspace"));
        workspace.child(REPORT_NAME).copyFrom(getClass().getResource("/xml/" + REPORT_NAME));
        workspace.child("settings-7.properties").write(
                "report.rules=${env_var:PARASOFT_DIR}/rules/${env_var:DOCS_DIR}/${env_var:DOCS_DIR}\n"
                        + "dtp.url=${env_var:DTP_URL}\n"
                        + "undefined.value=${env_var:CICD_1203_UNDEFINED}\n"
                        + "report.format=xml\n", "UTF-8");

        File buildRoot = temporary.newFolder("build");
        FreeStyleBuild build = Mockito.mock(FreeStyleBuild.class);
        Mockito.when(build.getRootDir()).thenReturn(buildRoot);
        String installationPath = installation.toString().replace('\\', '/');
        Mockito.when(build.getEnvironment(TaskListener.NULL)).thenReturn(new EnvVars(
                "BUILD_NUMBER", "7", "PARASOFT_DIR", installationPath, "DOCS_DIR", "docs", "DTP_URL", ""));

        ParasoftTool tool = Mockito.spy(new UnderTest());
        Mockito.doReturn(new Descriptor()).when((ReportScanningTool) tool).getDescriptor();
        tool.setLocalSettingsPath("settings-${BUILD_NUMBER}.properties");

        LogHandler logger = new LogHandler(TaskListener.NULL, TOOL_NAME);
        assertEquals(17, tool.scan(build, workspace, StandardCharsets.UTF_8, logger).getSize());
        Properties settings = ((ParasoftParser) tool.createParser()).getProperties();
        assertEquals(installationPath + "/rules/docs/docs", settings.getProperty("report.rules"));
        assertEquals("", settings.getProperty("dtp.url"));
        assertEquals("xml", settings.getProperty("report.format"));
        assertEquals("${env_var:CICD_1203_UNDEFINED}", settings.getProperty("undefined.value"));
        assertEquals(RULE_CONTENT, new RuleDocumentationReader(buildRoot).getRuleDoc(ANALYZER, RULE_ID));
    }

    @SuppressWarnings("serial")
    private class UnderTest
            extends ParasoftTool
    {
        @Override
        public String getActualPattern()
        {
            return REPORT_NAME;
        }

        @Override
        public String getPattern()
        {
            return REPORT_NAME;
        }

        @Override
        public String getActualId()
        {
            return TOOL_NAME;
        }

        @Override
        public String getActualName()
        {
            return TOOL_NAME;
        }
    }
}
