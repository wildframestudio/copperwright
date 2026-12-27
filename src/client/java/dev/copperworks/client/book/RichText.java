package dev.copperworks.client.book;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/**
 * El texto de las páginas, con las marcas del manual: {@code **negrita**}, {@code __destacado__}, {@code [enlace](entrada)},
 * líneas en blanco entre párrafos y {@code - } para las listas.
 */
final class RichText {
	/** Tinta del libro, la de los destacados y la de los enlaces. */
	static final int INK = 0xFF3B2416, STRONG = 0xFF8A3E12, LINK = 0xFF146B63;
	/** Lo que ocupa una línea y lo que separa dos párrafos. */
	static final int LINE = 10, GAP = 5;

	record Span(Component text, int color, String link, int x, int width) {
	}

	record Line(List<Span> spans, int gap) {
		int height() {
			return LINE + gap;
		}
	}

	private static final Pattern MARK = Pattern.compile("\\*\\*(.+?)\\*\\*|__(.+?)__|\\[(.+?)]\\((.+?)\\)");

	private record Word(String text, boolean bold, int color, String link, boolean space) {
	}

	private RichText() {
	}

	static List<Line> layout(String markup, Font font, int width) {
		List<Line> lines = new ArrayList<>();
		boolean paragraph = false;
		for (String raw : markup.split("\n", -1)) {
			if (raw.isBlank()) {
				paragraph = !lines.isEmpty();
				continue;
			}
			boolean bullet = raw.startsWith("- ");
			int indent = bullet ? font.width("• ") : 0;
			List<Span> spans = new ArrayList<>();
			if (bullet) {
				spans.add(new Span(Component.literal("•"), STRONG, null, 0, indent));
			}
			int x = indent;
			boolean first = true;
			List<Word> words = words(bullet ? raw.substring(2) : raw);
			for (int i = 0; i < words.size(); i++) {
				Word word = words.get(i);
				Style style = style(word);
				int space = word.space && x > indent ? font.width(Component.literal(" ").withStyle(style)) : 0;
				int w = font.width(Component.literal(word.text).withStyle(style));
				// Lo que va pegado (un paréntesis y lo que encierra) no se separa de línea.
				int glued = w;
				for (int j = i + 1; j < words.size() && !words.get(j).space; j++) {
					glued += font.width(Component.literal(words.get(j).text).withStyle(style(words.get(j))));
				}
				if (x > indent && word.space && x + space + glued > width) {
					lines.add(new Line(spans, first && paragraph ? GAP : 0));
					first = false;
					spans = new ArrayList<>();
					x = indent;
					space = 0;
				}
				x += space;
				spans.add(new Span(Component.literal(word.text).withStyle(style), word.color, word.link, x, w));
				x += w;
			}
			lines.add(new Line(spans, first && paragraph ? GAP : 0));
			paragraph = false;
		}
		return lines;
	}

	private static Style style(Word word) {
		return word.bold ? Style.EMPTY.withBold(true) : Style.EMPTY;
	}

	private static List<Word> words(String text) {
		List<Word> words = new ArrayList<>();
		Matcher matcher = MARK.matcher(text);
		int from = 0;
		boolean space = false;
		while (matcher.find()) {
			space = split(words, text.substring(from, matcher.start()), false, INK, null, space);
			if (matcher.group(1) != null) {
				space = split(words, matcher.group(1), true, INK, null, space);
			} else if (matcher.group(2) != null) {
				space = split(words, matcher.group(2), false, STRONG, null, space);
			} else {
				space = split(words, matcher.group(3), false, LINK, matcher.group(4), space);
			}
			from = matcher.end();
		}
		split(words, text.substring(from), false, INK, null, space);
		return words;
	}

	/** Añade las palabras de un trozo; devuelve si queda un espacio pendiente al final. */
	private static boolean split(List<Word> words, String text, boolean bold, int color, String link, boolean space) {
		StringBuilder word = new StringBuilder();
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (c == ' ') {
				if (!word.isEmpty()) {
					words.add(new Word(word.toString(), bold, color, link, space));
					word.setLength(0);
				}
				space = true;
			} else {
				word.append(c);
			}
		}
		if (!word.isEmpty()) {
			words.add(new Word(word.toString(), bold, color, link, space));
			return false;
		}
		return space;
	}
}
