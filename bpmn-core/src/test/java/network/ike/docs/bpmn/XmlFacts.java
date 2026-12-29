/*
 * Copyright © 2026 Knowledge Graphlet / IKE Network
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package network.ike.docs.bpmn;

import org.w3c.dom.Attr;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.TreeMap;

/**
 * What a BPMN file says, as a sorted list of facts, so that two files can be compared for the same
 * elements, identifiers, references and coordinates whatever prefixes, white space and order of
 * siblings each has.
 *
 * <p>One fact for each element: where it is (the identifier of the nearest element above it that
 * has one, and the names of the elements between), its name with its namespace, every attribute
 * with its value, and its text when it holds no element. The points of an edge are numbered,
 * since their order is the path. The order of other siblings is not compared, because the text
 * of a block does not keep it.
 */
final class XmlFacts {

    private XmlFacts() {
    }

    /** The facts of a file, sorted. */
    static List<String> of(String xml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            Document document = factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
            List<String> facts = new ArrayList<>();
            collect(document.getDocumentElement(), "(file)", "", facts);
            Collections.sort(facts);
            return facts;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** The facts of a file as one text, a fact to a line, for a difference that can be read. */
    static String text(String xml) {
        return String.join("\n", of(xml));
    }

    private static void collect(Element element, String owner, String path, List<String> facts) {
        String name = "{" + element.getNamespaceURI() + "}" + element.getLocalName();
        TreeMap<String, String> attributes = new TreeMap<>();
        NamedNodeMap all = element.getAttributes();
        for (int i = 0; i < all.getLength(); i++) {
            Attr attribute = (Attr) all.item(i);
            if (XMLConstants.XMLNS_ATTRIBUTE_NS_URI.equals(attribute.getNamespaceURI())) {
                continue;
            }
            String value = attribute.getValue();
            if (XMLConstants.W3C_XML_SCHEMA_INSTANCE_NS_URI.equals(attribute.getNamespaceURI())
                    && "type".equals(attribute.getLocalName()) && value.indexOf(':') >= 0) {
                value = value.substring(value.indexOf(':') + 1);
            }
            attributes.put(attribute.getNamespaceURI() == null ? attribute.getName()
                    : "{" + attribute.getNamespaceURI() + "}" + attribute.getLocalName(), value);
        }
        List<Element> children = new ArrayList<>();
        for (Node child = element.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element childElement) {
                children.add(childElement);
            }
        }
        String text = children.isEmpty() ? element.getTextContent().strip() : "";
        facts.add("in " + owner + path + " : " + name + " " + attributes + (text.isEmpty() ? "" : " \"" + text + "\""));

        String childOwner = owner;
        String childPath = path + "/" + element.getLocalName();
        if (element.hasAttribute("id")) {
            childOwner = element.getAttribute("id");
            childPath = "";
        }
        int point = 0;
        for (Element child : children) {
            String numbered = "waypoint".equals(child.getLocalName()) ? childPath + "#" + (++point) : childPath;
            collect(child, childOwner, numbered, facts);
        }
    }
}
