package configuraciones;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HtmlEscapeTest {

    @Test
    void escapaEtiquetasHtmlYJavascript() {
        String escaped = HtmlEscape.html("<script>alert(1)</script>");
        assertEquals("&lt;script&gt;alert(1)&lt;/script&gt;", escaped);
        assertFalse(escaped.contains("<script>"));
    }

    @Test
    void escapaCierreDeScriptParaEvitarBreakout() {
        String escaped = HtmlEscape.html("</script><script>alert(1)</script>");
        assertEquals("&lt;/script&gt;&lt;script&gt;alert(1)&lt;/script&gt;", escaped);
        assertFalse(escaped.contains("</script>"));
    }

    @Test
    void escapaAtributosYComillas() {
        assertEquals("&quot; onmouseover=&quot;alert(1)", HtmlEscape.attr("\" onmouseover=\"alert(1)"));
        assertEquals("O&#39;Higgins", HtmlEscape.attr("O'Higgins"));
        assertEquals("a &amp; b", HtmlEscape.html("a & b"));
    }

    @Test
    void valoresNulosOVaciosQuedanVacios() {
        assertEquals("", HtmlEscape.html(null));
        assertEquals("", HtmlEscape.html(""));
        assertEquals("", HtmlEscape.safeImageSrc(null));
    }

    @Test
    void safeImageSrcRechazaJavascriptYHtml() {
        assertEquals("", HtmlEscape.safeImageSrc("javascript:alert(1)"));
        assertEquals("", HtmlEscape.safeImageSrc("data:text/html;base64,PHNjcmlwdD4="));
        assertEquals("", HtmlEscape.safeImageSrc("\"><script>alert(1)</script>"));
    }

    @Test
    void safeImageSrcAceptaDataUrlDeImagenValidada() {
        String jpeg = "data:image/jpeg;base64,/9j/AAAA";
        assertEquals(jpeg, HtmlEscape.safeImageSrc(jpeg));
    }

    @Test
    void jsonParaScriptNoPermiteCerrarElBloque() {
        String json = JsonViews.toScriptJson(Map.of("nombre", "</script><script>alert(1)</script>"));
        assertFalse(json.contains("</script>"));
        assertTrue(json.contains("\\u003c/script\\u003e") || json.contains("\\u003c"));
    }
}
