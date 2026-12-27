package dev.copperworks.client.book;

import java.io.BufferedReader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.copperworks.CopperWorks;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.ItemStack;

/**
 * El contenido del manual: una categoría y una entrada por archivo JSON en {@code assets/copperworks/manual}, con los
 * textos en los idiomas de siempre ({@code manual.copperworks.*}). Los genera {@code tools/manual_content.py}.
 */
final class ManualContent {
	record Category(String id, ItemStack icon, int ribbon, int order, List<Entry> entries) {
		Component title() {
			return Component.translatable("manual.copperworks.category." + id);
		}

		Component description() {
			return Component.translatable("manual.copperworks.category." + id + ".desc");
		}
	}

	record Entry(String id, String category, ItemStack icon, int order, String unlock, List<String> items, List<JsonObject> pages,
			List<String> related) {
		Component title() {
			return Component.translatable("manual.copperworks.entry." + id);
		}
	}

	final Map<String, Category> categories = new LinkedHashMap<>();
	final Map<String, Entry> entries = new LinkedHashMap<>();

	private static ManualContent loaded;

	private ManualContent() {
	}

	/** Se vuelve a leer cada vez que se abre el libro: así un paquete de recursos o un idioma nuevo se ve al momento. */
	static ManualContent reload() {
		ManualContent content = new ManualContent();
		List<Category> categories = new ArrayList<>();
		read("manual/categories").forEach((id, json) -> categories.add(new Category(id, stack(json.get("icon").getAsString()),
				Integer.parseInt(json.get("ribbon").getAsString(), 16), json.get("order").getAsInt(), new ArrayList<>())));
		categories.sort(Comparator.comparingInt(Category::order));
		categories.forEach(category -> content.categories.put(category.id(), category));
		List<Entry> entries = new ArrayList<>();
		read("manual/entries").forEach((id, json) -> entries.add(new Entry(id, json.get("category").getAsString(),
				stack(json.get("icon").getAsString()), json.get("order").getAsInt(),
				json.has("unlock") ? json.get("unlock").getAsString() : "", strings(json.getAsJsonArray("items")),
				objects(json.getAsJsonArray("pages")), strings(json.getAsJsonArray("related")))));
		entries.sort(Comparator.comparingInt(Entry::order));
		for (Entry entry : entries) {
			Category category = content.categories.get(entry.category());
			if (category != null) {
				category.entries().add(entry);
				content.entries.put(entry.id(), entry);
			}
		}
		loaded = content;
		return content;
	}

	static ManualContent current() {
		return loaded != null ? loaded : reload();
	}

	/** La entrada que habla de ese objeto, o null. */
	Entry of(Identifier item) {
		String full = item.toString();
		for (Entry entry : entries.values()) {
			for (String id : entry.items()) {
				if (qualify(id).equals(full)) {
					return entry;
				}
			}
		}
		return null;
	}

	static String qualify(String id) {
		return id.contains(":") ? id : CopperWorks.MOD_ID + ":" + id;
	}

	static ItemStack stack(String id) {
		return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(qualify(id))));
	}

	private static Map<String, JsonObject> read(String folder) {
		Map<String, JsonObject> found = new LinkedHashMap<>();
		Map<Identifier, Resource> resources = Minecraft.getInstance().getResourceManager()
				.listResources(folder, path -> path.getNamespace().equals(CopperWorks.MOD_ID) && path.getPath().endsWith(".json"));
		resources.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(file -> {
			String path = file.getKey().getPath();
			String id = path.substring(folder.length() + 1, path.length() - ".json".length());
			try (BufferedReader reader = file.getValue().openAsReader()) {
				found.put(id, JsonParser.parseReader(reader).getAsJsonObject());
			} catch (Exception e) {
				CopperWorks.LOGGER.error("No se ha podido leer {} del manual", file.getKey(), e);
			}
		});
		return found;
	}

	static List<String> strings(JsonArray array) {
		List<String> out = new ArrayList<>();
		if (array != null) {
			array.forEach(e -> out.add(e.getAsString()));
		}
		return out;
	}

	private static List<JsonObject> objects(JsonArray array) {
		List<JsonObject> out = new ArrayList<>();
		if (array != null) {
			for (JsonElement e : array) {
				out.add(e.getAsJsonObject());
			}
		}
		return out;
	}
}
