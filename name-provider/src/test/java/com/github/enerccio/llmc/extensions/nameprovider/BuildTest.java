package com.github.enerccio.llmc.extensions.nameprovider;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** The import of the dataset (network, rewrites the committed name-lists.json) is no part of a normal build. */
class BuildTest {

    @Test
    void theImportOfTheNamesRunsOnlyWithItsProfile() throws Exception {
        Path pom = Path.of(System.getProperty("basedir", ".")).resolve("pom.xml");
        Document document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(pom.toFile());
        Element project = document.getDocumentElement();

        Element properties = child(project, "properties");
        assertEquals("none", child(properties, "names.import.phase").getTextContent().trim());

        Element importExecution = null;
        NodeList executions = child(project, "build").getElementsByTagName("execution");
        for (int i = 0; i < executions.getLength(); i++) {
            Element execution = (Element) executions.item(i);
            Element id = child(execution, "id");
            if (id != null && "import-popular-names".equals(id.getTextContent().trim())) {
                importExecution = execution;
            }
        }
        assertNotNull(importExecution);
        assertEquals("${names.import.phase}", child(importExecution, "phase").getTextContent().trim());

        Element profile = child(child(project, "profiles"), "profile");
        assertEquals("import-names", child(profile, "id").getTextContent().trim());
        assertEquals("generate-resources",
                child(child(profile, "properties"), "names.import.phase").getTextContent().trim());
    }

    private static Element child(Element parent, String name) {
        for (var node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && name.equals(element.getTagName())) {
                return element;
            }
        }
        return null;
    }
}
