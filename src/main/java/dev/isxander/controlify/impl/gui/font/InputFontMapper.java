/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.gui.font;

import com.google.common.collect.ImmutableMap;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import dev.isxander.controlify.api.action.Action;
import dev.isxander.controlify.api.action.ActionBinding;
import dev.isxander.controlify.api.action.Gesture;
import dev.isxander.controlify.impl.action.ActionImpl;
import dev.isxander.controlify.api.input.LogicalInput;
import dev.isxander.controlify.impl.controllermanager.ControllerType;
import dev.isxander.controlify.impl.platform.client.resource.SimpleControlifyReloadListener;
import dev.isxander.controlify.impl.utils.CUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.ExtraCodecs;
import org.jetbrains.annotations.Nullable;

import java.io.BufferedReader;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class InputFontMapper implements SimpleControlifyReloadListener<InputFontMapper.Preparations> {
	private ImmutableMap<ResourceLocation, FontMap> mappings = ImmutableMap.of();
	/// Never null: an empty map stands in until, or if, the default font mapping is missing.
	private FontMap defaultFontMap = emptyFontMap();

	/// One or more characters of the glyph set's font, rendered in sequence.
	private static final Codec<String> GLYPHS_CODEC = ExtraCodecs.NON_EMPTY_STRING;

	private static final Codec<Map<ResourceLocation, String>> FONT_MAP_CODEC = Codec.unboundedMap(ResourceLocation.CODEC, GLYPHS_CODEC);

	/// Fonts under this path hold input glyphs.
	public static final String GLYPH_FONT_PREFIX = "controller/";

	private static final FileToIdConverter fileToIdConverter = FileToIdConverter.json("controller/font_mapping");

	@Override
	public CompletableFuture<Preparations> load(ResourceManager manager, Executor executor) {
		return CompletableFuture.supplyAsync(() -> {
			Map<ResourceLocation, Resource> mappingResources = fileToIdConverter.listMatchingResources(manager);
			Map<ResourceLocation, FontMap> mappings = mappingResources.entrySet().stream().flatMap(entry -> {
				ResourceLocation rl = entry.getKey();
				Resource resource = entry.getValue();

				ResourceLocation namespace = fileToIdConverter.fileToId(rl);
				try (BufferedReader reader = resource.openAsReader()) {
					JsonElement element = JsonParser.parseReader(reader);
					FontMap map = FONT_MAP_CODEC.parse(JsonOps.INSTANCE, element)
							.resultOrPartial(CUtil.LOGGER::error)
							.map(glyphs -> new FontMap(namespace, glyphs))
							.orElse(null);
					if (map != null) {
						return Stream.of(Pair.of(namespace, map));
					}
				} catch (Exception e) {
					CUtil.LOGGER.error("Failed to load font mappings for id {}", namespace, e);
				}

				return Stream.empty();
			}).collect(Collectors.toMap(Pair::getFirst, Pair::getSecond));

			return new Preparations(mappings);
		});
	}

	@Override
	public CompletableFuture<Void> apply(Preparations data, ResourceManager manager, Executor executor) {
		return CompletableFuture.runAsync(() -> {
			ImmutableMap.Builder<ResourceLocation, FontMap> builder = ImmutableMap.builder();
			data.mappings().forEach(builder::put);
			mappings = builder.build();
			FontMap loadedDefault = mappings.get(ControllerType.DEFAULT.id());
			if (loadedDefault == null) {
				CUtil.LOGGER.error("No default input font mapping ({}) was loaded; input glyphs will be unknown", ControllerType.DEFAULT.id());
			}
			defaultFontMap = loadedDefault != null ? loadedDefault : emptyFontMap();
		}, executor);
	}

	private static FontMap emptyFontMap() {
		return new FontMap(ControllerType.DEFAULT.id(), Map.of());
	}

	public FontMap getMappings(ResourceLocation namespace) {
		return mappings.getOrDefault(namespace, defaultFontMap);
	}

	/// The action's binding as shown in prompts: see {@link ActionImpl#displayedBinding()}.
	public MutableComponent getComponentFromAction(ResourceLocation namespace, @Nullable Action action) {
		// ActionImpl is the only implementation; null means the action doesn't exist for this controller
		if (action instanceof ActionImpl impl) {
			Optional<ActionBinding> binding = impl.displayedBinding();
			if (binding.isPresent()) {
				return getComponentFromBinding(namespace, binding.get(), impl.activatorConfig().displayGesture(binding.get()));
			}
		}
		// TODO: implement some sort of "unbound" character
		return Component.literal("?");
	}

	/// The binding's input glyph followed by the badge for {@code gesture}, if it has one.
	public MutableComponent getComponentFromBinding(ResourceLocation namespace, @Nullable ActionBinding binding, Optional<Gesture> gesture) {
		if (binding == null) {
			return getComponentFromInput(namespace, null);
		}
		var input = getComponentFromInput(namespace, binding.input());
		return gesture.flatMap(shown -> gestureBadge(getMappings(namespace), shown))
				.map(badge -> Component.empty().append(input).append(badge))
				.orElse(input);
	}

	/// The glyphs mapped to `controlify:gesture/<name>`. A glyph set positions them itself, usually with
	/// a negative space so the badge overlaps the input glyph before it.
	/// Gestures with no mapping have no badge. The default glyph set only maps the long gestures, as
	/// the others can't share an input with each other, so a plain glyph is never ambiguous.
	private Optional<MutableComponent> gestureBadge(FontMap fontMap, Gesture gesture) {
		return findGlyphs(fontMap, CUtil.rl("gesture/" + gesture.getSerializedName()))
				.map(mapped -> createComponent(mapped.glyphs(), mapped.fontMap()));
	}

	public MutableComponent getComponentFromInput(ResourceLocation namespace, @Nullable LogicalInput input) {
		if (input == null) {
			return Component.literal("<unbound>");
		}

		FontMap fontMap = getMappings(namespace);
		return switch (input) {
			case LogicalInput.Single(var physicalInput) -> inputComponent(fontMap, physicalInput);
			case LogicalInput.ModifiedChord(var modifiers, var trigger) -> {
				MutableComponent component = Component.empty();
				boolean previousWasText = false;
				boolean first = true;
				for (ResourceLocation modifier : modifiers) {
					boolean text = findGlyphs(fontMap, modifier).isEmpty();
					if (!first && (text || previousWasText)) {
						component.append(plus());
					}
					component.append(inputComponent(fontMap, modifier));
					previousWasText = text;
					first = false;
				}
				component.append(plus());
				yield component.append(inputComponent(fontMap, trigger));
			}
		};
	}

	private static MutableComponent plus() {
		return Component.literal("+").withStyle(style -> style.withFont(Style.DEFAULT_FONT));
	}

	/// The input's glyph, or a short text label for inputs no font mapping covers.
	private MutableComponent inputComponent(FontMap fontMap, ResourceLocation input) {
		return findGlyphs(fontMap, input)
				.map(mapped -> createComponent(mapped.glyphs(), mapped.fontMap()))
				.orElseGet(() -> Component.literal(fallbackLabel(input)).withStyle(style -> style.withFont(Style.DEFAULT_FONT)));
	}

	/// `button/3` is `B3`, `axis/1/positive` is `A1+`, `axis/1/negative` is `A1-`, `hat/0/up` is `H0` plus an arrow.
	static String fallbackLabel(ResourceLocation input) {
		String[] parts = input.getPath().split("/");
		try {
			if (parts.length == 2 && parts[0].equals("button")) {
				return "B" + Integer.parseInt(parts[1]);
			}
			if (parts.length == 3 && parts[0].equals("axis")) {
				return "A" + Integer.parseInt(parts[1]) + (parts[2].equals("negative") ? "-" : "+");
			}
			if (parts.length == 3 && parts[0].equals("hat")) {
				String arrow = switch (parts[2]) {
					case "up" -> "\u2191";
					case "right" -> "\u2192";
					case "down" -> "\u2193";
					case "left" -> "\u2190";
					default -> parts[2];
				};
				return "H" + Integer.parseInt(parts[1]) + arrow;
			}
		} catch (NumberFormatException ignored) {
		}
		return input.getPath();
	}

	private MutableComponent createComponent(String literal, FontMap fontMap) {
		return Component.literal(literal).withStyle(style -> style
				// 1.21.1: styles have no shadow colour, FontStringRenderOutputMixin removes the shadow by this font prefix
				.withFont(fontMap.namespace().withPrefix(GLYPH_FONT_PREFIX))
				.withColor(0xFFFFFFFF)); // override color of font renderer so the glyph always renders properly
	}

	private Optional<MappedGlyphs> findGlyphs(FontMap fontMap, ResourceLocation key) {
		String glyphs = fontMap.glyphs().get(key);
		if (glyphs != null) {
			return Optional.of(new MappedGlyphs(glyphs, fontMap));
		}

		// fallback to default icon set if there is no mapping
		glyphs = defaultFontMap.glyphs().get(key);
		if (glyphs != null) {
			return Optional.of(new MappedGlyphs(glyphs, defaultFontMap));
		}

		return Optional.empty();
	}

	@Override
	public ResourceLocation getReloadId() {
		return CUtil.rl("font_mappings");
	}

	public record Preparations(Map<ResourceLocation, FontMap> mappings) {
	}
	public record FontMap(ResourceLocation namespace, Map<ResourceLocation, String> glyphs) {
	}

	private record MappedGlyphs(String glyphs, FontMap fontMap) {
	}
}
