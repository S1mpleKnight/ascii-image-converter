package ivan.zelezinski.ascii;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.Optional;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

final class SvgXmlGuard {

	private static final String DISALLOW_DOCTYPE = "http://apache.org/xml/features/disallow-doctype-decl";

	private SvgXmlGuard() {
	}

	static void inspect(byte[] svgBytes) {
		Document document = parse(svgBytes);
		Element root = document.getDocumentElement();
		if (root == null || !isSvgRoot(root)) {
			throw new UnreadableImageException(new IOException("SVG root is missing"));
		}
		rejectUnsafeTree(document);
		rejectOversizedDeclaredSize(root);
	}

	private static boolean isSvgRoot(Element root) {
		String localName = Optional.ofNullable(root.getLocalName()).orElse(root.getTagName());
		return "svg".equalsIgnoreCase(localName);
	}

	private static Document parse(byte[] svgBytes) {
		try {
			DocumentBuilderFactory factory = DocumentBuilderFactory.newDefaultInstance();
			factory.setNamespaceAware(true);
			factory.setXIncludeAware(false);
			factory.setExpandEntityReferences(false);
			factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
			factory.setFeature(DISALLOW_DOCTYPE, true);
			factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
			factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
			return factory.newDocumentBuilder().parse(new ByteArrayInputStream(svgBytes));
		} catch (ParserConfigurationException | SAXException | IOException | IllegalArgumentException ex) {
			throw new UnreadableImageException(ex);
		}
	}

	private static void rejectUnsafeTree(Document document) {
		NodeList nodes = document.getElementsByTagName("*");
		for (int i = 0; i < nodes.getLength(); i++) {
			Node node = nodes.item(i);
			if (node.getNodeType() != Node.ELEMENT_NODE) {
				continue;
			}
			Element element = (Element) node;
			String name = localName(element);
			if ("script".equals(name) || "foreignobject".equals(name)) {
				throw new UnreadableImageException(new IOException("SVG script is not allowed"));
			}
			rejectUnsafeAttributes(element);
		}
	}

	private static void rejectUnsafeAttributes(Element element) {
		NamedNodeMap attributes = element.getAttributes();
		for (int i = 0; i < attributes.getLength(); i++) {
			Node attribute = attributes.item(i);
			String name = localName(attribute);
			String value = Optional.ofNullable(attribute.getNodeValue()).orElse("");
			if (name.startsWith("on")) {
				throw new UnreadableImageException(new IOException("SVG script is not allowed"));
			}
			if (containsJavascript(value) || containsExternalUrlFunction(value)) {
				throw new UnreadableImageException(new IOException("SVG external resource is not allowed"));
			}
			if (isReferenceAttribute(name) && isExternalReference(value)) {
				throw new UnreadableImageException(new IOException("SVG external resource is not allowed"));
			}
		}
	}

	private static void rejectOversizedDeclaredSize(Element root) {
		Double width = pixelLength(root.getAttribute("width"));
		Double height = pixelLength(root.getAttribute("height"));
		if (width == null || height == null) {
			double[] viewBox = viewBoxSize(root.getAttribute("viewBox"));
			if (viewBox != null) {
				if (width == null) {
					width = viewBox[0];
				}
				if (height == null) {
					height = viewBox[1];
				}
			}
		}
		if (width != null && height != null && isOversized(width, height)) {
			throw new ImageTooLargeException();
		}
		if (width != null && width > AsciiConverter.MAX_SOURCE_SIDE) {
			throw new ImageTooLargeException();
		}
		if (height != null && height > AsciiConverter.MAX_SOURCE_SIDE) {
			throw new ImageTooLargeException();
		}
	}

	private static boolean isOversized(double width, double height) {
		return width > AsciiConverter.MAX_SOURCE_SIDE
				|| height > AsciiConverter.MAX_SOURCE_SIDE
				|| width * height > AsciiConverter.MAX_SOURCE_PIXELS;
	}

	private static Double pixelLength(String raw) {
		if (raw == null) {
			return null;
		}
		String value = raw.strip().toLowerCase(Locale.ROOT);
		if (value.isEmpty() || value.endsWith("%")) {
			return null;
		}
		if (value.endsWith("px")) {
			value = value.substring(0, value.length() - 2).strip();
		}
		try {
			double parsed = Double.parseDouble(value);
			if (!Double.isFinite(parsed) || parsed <= 0) {
				return null;
			}
			return parsed;
		} catch (NumberFormatException ex) {
			return null;
		}
	}

	private static double[] viewBoxSize(String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}
		String[] parts = raw.strip().split("[\\s,]+");
		if (parts.length != 4) {
			return null;
		}
		try {
			double width = Double.parseDouble(parts[2]);
			double height = Double.parseDouble(parts[3]);
			if (!Double.isFinite(width) || !Double.isFinite(height) || width <= 0 || height <= 0) {
				return null;
			}
			return new double[] {width, height};
		} catch (NumberFormatException ex) {
			return null;
		}
	}

	private static boolean isReferenceAttribute(String name) {
		return "href".equals(name) || "src".equals(name);
	}

	private static boolean isExternalReference(String value) {
		String trimmed = value.strip();
		return !trimmed.isEmpty() && !trimmed.startsWith("#");
	}

	private static boolean containsJavascript(String value) {
		return value.toLowerCase(Locale.ROOT).contains("javascript:");
	}

	private static boolean containsExternalUrlFunction(String value) {
		String lower = value.toLowerCase(Locale.ROOT);
		int index = 0;
		while (true) {
			int start = lower.indexOf("url(", index);
			if (start < 0) {
				return false;
			}
			int end = lower.indexOf(')', start + 4);
			if (end < 0) {
				return true;
			}
			String target = value.substring(start + 4, end).strip().replace("\"", "").replace("'", "");
			if (!target.startsWith("#")) {
				return true;
			}
			index = end + 1;
		}
	}

	private static String localName(Node node) {
		return Optional.ofNullable(node.getLocalName()).orElse(node.getNodeName()).toLowerCase(Locale.ROOT);
	}

}
