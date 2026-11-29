package com.galacticpurpose.worldgen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

class BiomeFeatureOrderTest {

	@Test
	void allExoplanetDimensionsHaveAcyclicBiomeFeatureOrdering() throws IOException {
		Path resourcesRoot = Path.of("src/main/resources/data/galacticpurpose");
		Path dimDir = resourcesRoot.resolve("dimension");
		Path biomeDir = resourcesRoot.resolve("worldgen/biome");
		assertTrue(Files.isDirectory(dimDir), "Dimension data folder must exist");

		List<Path> dimensionFiles;
		try (var stream = Files.list(dimDir)) {
			dimensionFiles = stream.filter(p -> p.toString().endsWith(".json")).toList();
		}
		assertTrue(dimensionFiles.size() >= 4, "Expected all 4 exoplanet dimensions");

		for (Path dimFile : dimensionFiles) {
			JsonObject dimJson = JsonParser.parseString(Files.readString(dimFile)).getAsJsonObject();
			JsonObject biomeSource = dimJson.getAsJsonObject("generator").getAsJsonObject("biome_source");
			if (!biomeSource.has("biomes")) {
				continue;
			}

			Set<String> biomeIds = new LinkedHashSet<>();
			for (JsonElement el : biomeSource.getAsJsonArray("biomes")) {
				biomeIds.add(el.getAsJsonObject().get("biome").getAsString());
			}

			Map<FeatureStepKey, Set<FeatureStepKey>> graph = new LinkedHashMap<>();
			Map<String, Integer> featureStepById = new HashMap<>();

			for (String biomeId : biomeIds) {
				if (!biomeId.startsWith("galacticpurpose:")) {
					continue;
				}
				String name = biomeId.substring("galacticpurpose:".length());
				Path biomePath = biomeDir.resolve(name + ".json");
				assertTrue(Files.exists(biomePath), "Missing biome JSON: " + biomePath);

				JsonObject biomeJson = JsonParser.parseString(Files.readString(biomePath)).getAsJsonObject();
				JsonArray steps = biomeJson.getAsJsonArray("features");
				FeatureStepKey prev = null;
				for (int step = 0; step < steps.size(); step++) {
					for (JsonElement featEl : steps.get(step).getAsJsonArray()) {
						String featId = featEl.getAsString();
						Integer existingStep = featureStepById.putIfAbsent(featId, step);
						if (existingStep != null && existingStep != step) {
							fail("Dimension " + dimFile.getFileName() + " places feature " + featId
								+ " in multiple steps (" + existingStep + " vs " + step + ")");
						}
						FeatureStepKey cur = new FeatureStepKey(step, featId);
						graph.computeIfAbsent(cur, k -> new LinkedHashSet<>());
						if (prev != null && !prev.equals(cur)) {
							graph.get(prev).add(cur);
						}
						prev = cur;
					}
				}
			}

			assertAcyclic(dimFile.getFileName().toString(), graph);
		}
	}

	private static void assertAcyclic(String dimName, Map<FeatureStepKey, Set<FeatureStepKey>> graph) {
		Map<FeatureStepKey, Integer> inDegree = new HashMap<>();
		for (FeatureStepKey node : graph.keySet()) {
			inDegree.putIfAbsent(node, 0);
			for (FeatureStepKey next : graph.get(node)) {
				inDegree.merge(next, 1, Integer::sum);
			}
		}
		Deque<FeatureStepKey> queue = new ArrayDeque<>();
		for (var entry : inDegree.entrySet()) {
			if (entry.getValue() == 0) {
				queue.add(entry.getKey());
			}
		}
		int visited = 0;
		while (!queue.isEmpty()) {
			FeatureStepKey cur = queue.removeFirst();
			visited++;
			for (FeatureStepKey next : graph.getOrDefault(cur, Set.of())) {
				int deg = inDegree.merge(next, -1, Integer::sum);
				if (deg == 0) {
					queue.add(next);
				}
			}
		}
		if (visited != graph.size()) {
			List<FeatureStepKey> remaining = new ArrayList<>();
			Set<FeatureStepKey> ok = new HashSet<>();
			for (var e : inDegree.entrySet()) {
				if (e.getValue() > 0) {
					remaining.add(e.getKey());
				} else {
					ok.add(e.getKey());
				}
			}
			fail("Feature order cycle detected in " + dimName + ": " + remaining);
		}
	}

	private record FeatureStepKey(int step, String featureId) {
	}
}
