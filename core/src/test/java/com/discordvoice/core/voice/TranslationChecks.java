package com.discordvoice.core.voice;

import com.discordvoice.core.client.ConnectionStatus;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class TranslationChecks {
  public static void main(String[] args) throws Exception {
    Path i18n = Path.of("src/main/resources/assets/discordvoice/i18n");
    JsonObject english = read(i18n.resolve("en_us.json"));
    Set<String> keys = keys(english, "");
    for (String lang : new String[]{"es_es", "de_de"}) {
      RegressionChecks.equal(keys, keys(read(i18n.resolve(lang + ".json")), ""));
    }
    for (ConnectionStatus status : ConnectionStatus.values()) {
      RegressionChecks.equal(true, keys.contains("discordvoice.settings.discordStatus.states." + status.key()));
    }
    for (String key : new String[]{"channel", "speaker", "muted", "deafened", "serverMuted"}) {
      RegressionChecks.equal(true, keys.contains("discordvoice.hudWidget.discordVoice.preview." + key));
    }
    System.out.println("Translation keys checked: " + keys.size() + " per language.");
  }

  private static JsonObject read(Path path) throws Exception {
    try (var reader = Files.newBufferedReader(path)) { return JsonParser.parseReader(reader).getAsJsonObject(); }
  }

  private static Set<String> keys(JsonObject object, String prefix) {
    Set<String> result = new HashSet<>();
    for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
      String key = prefix.isEmpty() ? entry.getKey() : prefix + "." + entry.getKey();
      JsonElement value = entry.getValue();
      if (value.isJsonObject()) result.addAll(keys(value.getAsJsonObject(), key));
      else {
        RegressionChecks.equal(true, value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() && !value.getAsString().isBlank());
        result.add(key);
      }
    }
    return result;
  }
}
