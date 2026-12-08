package de.patrick.schmidt.blogcms.theme;

import de.patrick.schmidt.blogcms.config.ThemeProperties;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ThemeContentSecurityPolicyTest {

    @Test
    void inlineScriptsAreAllowedByHashAndExtraSourcesAreMerged() {
        ThemeProperties properties = new ThemeProperties();
        properties.setCsp(Map.of("font-src", List.of("https://fonts.gstatic.com")));
        String html = """
                <html><head>
                <script>alert(1)</script>
                <script type="module" crossorigin src="/themes/default/assets/index.js"></script>
                </head></html>
                """;

        String policy = new ThemeContentSecurityPolicy(properties).forHtml(html);

        // echo -n 'alert(1)' | openssl dgst -sha256 -binary | base64
        assertThat(policy).contains("script-src 'self' 'sha256-bhHHL3z2vDgxUt0W3dWQOrprscmda2Y5pLsLg4GF+pI='");
        assertThat(policy).contains("font-src 'self' data: https://fonts.gstatic.com");
        assertThat(policy).contains("connect-src 'self'").contains("object-src 'none'");
        assertThat(policy).doesNotContain("script-src 'self' 'unsafe-inline'");
        assertThat(ThemeContentSecurityPolicy.inlineScriptHashes(html)).hasSize(1);
    }

    @Test
    void hashIgnoresWindowsLineEndingsLikeTheBrowser() {
        String lf = "<script>\n  a()\n</script>";
        assertThat(ThemeContentSecurityPolicy.inlineScriptHashes(lf.replace("\n", "\r\n")))
                .isEqualTo(ThemeContentSecurityPolicy.inlineScriptHashes(lf));
    }
}
