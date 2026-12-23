/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.contextual;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import dev.isxander.controlify.fabric.impl.platform.FabricPlatformMainImpl;
import dev.isxander.controlify.fabric.impl.platform.client.FabricPlatformClientImpl;
import dev.isxander.controlify.impl.platform.client.PlatformClientUtil;
import dev.isxander.controlify.impl.platform.main.PlatformMainUtil;
import dev.isxander.controlify.impl.utils.CUtil;
import dev.isxander.controlify.impl.utils.PlaceholderLookupProvider;
import net.minecraft.SharedConstants;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.TagLoader;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.vehicle.ChestBoat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.pattern.BlockInWorld;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import sun.misc.Unsafe;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/// Loads the shipped contextual files like the game does and checks what they say about 1.21.1's content.
/// The files are main's, so they also refer to content that 1.21.1 doesn't have.
class ContextualResourcesTest {
	private static final Path CONTEXTUAL = Path.of("assets", "controlify", "controller", "contextual");

	private static Path mainResources;
	private static RegistryAccess registries;
	private static Level level;
	private static Map<ResourceLocation, ContextualPredicate> facts;
	private static List<TriggerEffectRule> triggerRules;
	private static List<JsonElement> triggerRulesJson;

	@BeforeAll
	static void load() throws Exception {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		PlatformMainUtil.IMPL = new FabricPlatformMainImpl();
		// answers tag queries, which use the bundled convention tags since no server sent any
		PlatformClientUtil.IMPL = new FabricPlatformClientImpl();

		registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
		var vanilla = new MultiPackResourceManager(PackType.SERVER_DATA, List.of(ServerPacksSource.createVanillaPackSource()));
		bindTags(BuiltInRegistries.ITEM, vanilla);
		bindTags(BuiltInRegistries.BLOCK, vanilla);
		bindTags(BuiltInRegistries.ENTITY_TYPE, vanilla);
		level = createLevel();

		mainResources = roots().stream().filter(root -> Files.exists(root.resolve(CONTEXTUAL).resolve("facts/container.json")))
				.findFirst().orElseThrow();
		facts = new HashMap<>();
		for (String domain : List.of("in_game", "container")) {
			JsonElement json = read(mainResources.resolve(CONTEXTUAL).resolve("facts/" + domain + ".json"));
			for (FactDefinition fact : resolve(FactDefinition.LIST_CODEC, json)) {
				facts.put(fact.id(), fact.predicate());
			}
		}
		JsonElement triggerJson = read(mainResources.resolve(CONTEXTUAL).resolve("trigger_effect/in_game.json"));
		triggerRules = resolve(RuleSet.createCodec(TriggerEffectRule.CODEC), triggerJson).rules();
		triggerRulesJson = triggerJson.getAsJsonObject().getAsJsonArray("rules").asList();
	}

	@TestFactory
	Stream<DynamicTest> everyShippedFileLoadsAndResolves() {
		Map<String, Codec<?>> codecs = Map.of(
				"facts", FactDefinition.LIST_CODEC,
				"guide", RuleSet.createCodec(GuideRule.CODEC),
				"trigger_effect", RuleSet.createCodec(TriggerEffectRule.CODEC),
				"feedback", RuleSet.createCodec(FeedbackRule.CODEC)
		);
		List<Path> files = roots().stream().flatMap(root -> {
			try (Stream<Path> walk = Files.walk(root)) {
				return walk.filter(file -> file.toString().endsWith(".json") && codecs.containsKey(file.getParent().getFileName().toString()))
						.filter(file -> file.getParent().getParent().endsWith("controller/contextual"))
						.toList().stream();
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}).toList();
		assertTrue(files.stream().anyMatch(file -> file.toString().contains("legacy_console")), "legacy_console wasn't checked");

		return files.stream().map(file -> DynamicTest.dynamicTest(
				file.toString(),
				() -> resolve(codecs.get(file.getParent().getFileName().toString()), read(file))
		));
	}

	@Test
	void itemsWinTheSameTriggerEffectsAsOnMain() {
		assertUses("predicates", "minecraft:blocks_attacks", Items.SHIELD);
		assertUses("predicates", "minecraft:consumable", Items.APPLE);
		assertUses("predicates", "minecraft:consumable", Items.POTION);
		assertUses("predicates", "minecraft:consumable", Items.MILK_BUCKET);
		assertUses("predicates", "minecraft:instrument", Items.GOAT_HORN);
		assertUses("predicates", "minecraft:equippable", Items.IRON_CHESTPLATE);
		assertUses("predicates", "minecraft:equippable", Items.ELYTRA);
		assertUses("predicates", "minecraft:use_cooldown", Items.ENDER_PEARL);
		assertUses("predicates", "minecraft:use_cooldown", Items.WIND_CHARGE);
		assertUses("items", "#c:tools/bow", Items.BOW);
		assertUses("items", "#c:tools/brush", Items.BRUSH);
		assertUses("items", "#c:tools/fishing_rod", Items.FISHING_ROD);
		assertUses("items", "#c:tools/trident", Items.TRIDENT);
		assertUses("items", "#minecraft:eggs", Items.EGG);
		assertUses("items", "minecraft:spyglass", Items.SPYGLASS);

		assertEquals("none", winningUseRule(ItemStack.EMPTY));
		assertEquals("none", winningUseRule(new ItemStack(Items.STICK)));
		assertEquals("none", winningUseRule(new ItemStack(Items.DIAMOND_SWORD)));
		assertEquals("none", winningUseRule(new ItemStack(Items.STONE)));
	}

	@Test
	void crossbowEffectDependsOnItsCharge() {
		ItemStack crossbow = new ItemStack(Items.CROSSBOW);
		String uncharged = winningUseRule(crossbow);
		crossbow.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.of(new ItemStack(Items.ARROW)));
		String charged = winningUseRule(crossbow);

		assertEquals("{\"components\":{\"minecraft:charged_projectiles\":[]}}", uncharged);
		assertEquals("{\"predicates\":{\"minecraft:charged_projectiles\":{}}}", charged);
	}

	@Test
	void bundleEffectNeedsContents() {
		ItemStack bundle = new ItemStack(Items.BUNDLE);
		assertEquals("none", winningUseRule(bundle));

		bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(List.of(new ItemStack(Items.STICK))));
		assertNotEquals("none", winningUseRule(bundle));
	}

	@Test
	void itemFacts() {
		assertTrue(evaluate("main_hand_is_tool", itemState("main_hand", new ItemStack(Items.IRON_PICKAXE))));
		assertFalse(evaluate("main_hand_is_tool", itemState("main_hand", new ItemStack(Items.SHIELD))));
		assertTrue(evaluate("hovering_item_is_bundle", itemState("hovering_slot", new ItemStack(Items.BUNDLE))));
		assertFalse(evaluate("hovering_item_is_bundle", itemState("hovering_slot", new ItemStack(Items.CHEST))));
		assertFalse(evaluate("hovering_item", itemState("hovering_slot", ItemStack.EMPTY)));
		assertFalse(evaluate("selected_bundle_slot", itemState("hovering_slot", new ItemStack(Items.BUNDLE))));
	}

	@Test
	void waterAndGlidingFlagsAreChecked() throws Exception {
		Entity self = new ArmorStand(EntityType.ARMOR_STAND, level);
		assertFalse(evaluate("in_water", entityState("self", self)));
		assertFalse(evaluate("elytra_flying", entityState("self", self)));

		Field water = Entity.class.getDeclaredField("wasTouchingWater");
		water.setAccessible(true);
		water.setBoolean(self, true);
		assertTrue(evaluate("in_water", entityState("self", self)));
		assertFalse(evaluate("elytra_flying", entityState("self", self)));

		water.setBoolean(self, false);
		setSharedFlag(self, 7);
		assertFalse(evaluate("in_water", entityState("self", self)));
		assertTrue(evaluate("elytra_flying", entityState("self", self)));
		assertFalse(evaluate("creative_flying", entityState("self", self)));
	}

	@Test
	void boats() {
		for (Boat.Type wood : Boat.Type.values()) {
			Boat boat = new Boat(EntityType.BOAT, level);
			boat.setVariant(wood);
			assertFalse(evaluate("looking_at_chest_boat", entityState("hit_result", boat)), wood.getName());
			assertTrue(evaluate("looking_at_rideable", entityState("hit_result", boat)), wood.getName());

			ChestBoat chestBoat = new ChestBoat(EntityType.CHEST_BOAT, level);
			chestBoat.setVariant(wood);
			assertTrue(evaluate("looking_at_chest_boat", entityState("hit_result", chestBoat)), wood.getName());
			assertTrue(evaluate("looking_at_rideable", entityState("hit_result", chestBoat)), wood.getName());
		}
	}

	@Test
	void saddles() throws Exception {
		Horse horse = new Horse(EntityType.HORSE, level);
		assertFalse(evaluate("looking_at_rideable", entityState("hit_result", horse)));

		Method setFlag = net.minecraft.world.entity.animal.horse.AbstractHorse.class.getDeclaredMethod("setFlag", int.class, boolean.class);
		setFlag.setAccessible(true);
		setFlag.invoke(horse, 4, true);
		assertTrue(horse.isSaddled());
		assertTrue(evaluate("looking_at_rideable", entityState("hit_result", horse)));

		assertFalse(evaluate("looking_at_rideable", entityState("hit_result", new ArmorStand(EntityType.ARMOR_STAND, level))));
	}

	@Test
	void blockFacts() {
		assertTrue(evaluate("looking_at_container", blockState(Blocks.CHEST.defaultBlockState())));
		assertTrue(evaluate("looking_at_container", blockState(Blocks.RED_SHULKER_BOX.defaultBlockState())));
		assertFalse(evaluate("looking_at_container", blockState(Blocks.STONE.defaultBlockState())));

		BlockState door = Blocks.OAK_DOOR.defaultBlockState();
		assertTrue(evaluate("looking_at_closed_openable", blockState(door)));
		assertTrue(evaluate("looking_at_open_openable", blockState(door.setValue(DoorBlock.OPEN, true))));
		assertFalse(evaluate("looking_at_closed_openable", blockState(Blocks.IRON_DOOR.defaultBlockState())));
	}

	@Test
	void factsAboutContentFromLaterVersionsAreFalse() {
		Entity self = new ArmorStand(EntityType.ARMOR_STAND, level);
		assertFalse(evaluate("riding_happy_ghast", entityState("self", self)));
		assertFalse(evaluate("riding_saddled_nautilus", entityState("self", self)));

		for (Item item : BuiltInRegistries.ITEM) {
			var state = itemState("main_hand", new ItemStack(item));
			for (String predicate : List.of(
					"{'items':'#minecraft:spears'}",
					"{'items':'#minecraft:harnesses'}",
					"{'items':'minecraft:mace_of_the_future'}",
					"{'predicates':{'minecraft:kinetic_weapon':{}}}",
					"{'predicates':{'minecraft:piercing_weapon':{}}}",
					"{'components':{'minecraft:kinetic_weapon':{'anything':1}}}"
			)) {
				assertFalse(itemPredicate(predicate).matches(state), item + " " + predicate);
			}
		}
	}

	@Test
	void unknownIdsInAListDontAffectTheOthers() {
		var predicate = itemPredicate("{'items':['minecraft:not_an_item','minecraft:apple']}");
		assertTrue(predicate.matches(itemState("main_hand", new ItemStack(Items.APPLE))));
		assertFalse(predicate.matches(itemState("main_hand", new ItemStack(Items.STICK))));
	}

	/// Fields whose JSON has a different shape in 1.21.1's own predicates.
	@Test
	void laterVersionPredicateShapes() {
		ItemStack named = new ItemStack(Items.STICK);
		named.set(DataComponents.CUSTOM_NAME, Component.literal("Foo"));
		ItemStack healing = PotionContents.createItemStack(Items.POTION, Potions.HEALING);
		ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);

		assertTrue(itemPredicate("{'components':{'custom_name':'Foo'}}").matches(itemState("main_hand", named)));
		assertFalse(itemPredicate("{'components':{'custom_name':'Bar'}}").matches(itemState("main_hand", named)));
		assertTrue(itemPredicate("{'components':{'glider':{}}}").matches(itemState("main_hand", new ItemStack(Items.ELYTRA))));
		assertFalse(itemPredicate("{'components':{'glider':{}}}").matches(itemState("main_hand", named)));

		assertTrue(itemPredicate("{'predicates':{'potion_contents':{'potions':'healing'}}}").matches(itemState("main_hand", healing)));
		assertFalse(itemPredicate("{'predicates':{'potion_contents':{'potions':['swiftness','not_a_potion']}}}").matches(itemState("main_hand", healing)));
		assertTrue(itemPredicate("{'predicates':{'potion_contents':{'effects':{'contains':[{'instant_health':{}}]}}}}").matches(itemState("main_hand", healing)));
		assertFalse(itemPredicate("{'predicates':{'potion_contents':{'effects':{'contains':[{'speed':{}}]}}}}").matches(itemState("main_hand", healing)));

		String modifier = "{'predicates':{'attribute_modifiers':{'modifiers':{'contains':[{'attribute':'%s'}]}}}}";
		assertTrue(itemPredicate(modifier.formatted("attack_damage")).matches(itemState("main_hand", pickaxe)));
		assertFalse(itemPredicate(modifier.formatted("not_an_attribute")).matches(itemState("main_hand", pickaxe)));
	}

	@Test
	void slotNamesOfLaterVersions() {
		var saddle = resolve(ContextualPredicate.CODEC, JsonParser.parseString(
				"{'slot':'controlify:self','entity':{'slots':{'saddle':{'items':'saddle'}}}}"));
		var armor = resolve(ContextualPredicate.CODEC, JsonParser.parseString(
				"{'slot':'controlify:self','entity':{'slots':{'armor.head':{'items':'iron_helmet'},'mob.inventory.*':{}}}}"));
		ArmorStand stand = new ArmorStand(EntityType.ARMOR_STAND, level);
		stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));

		assertFalse(evaluate(saddle, entityState("self", stand)));
		// an armor stand has no such inventory
		assertFalse(evaluate(armor, entityState("self", stand)));
		assertTrue(ContextualPredicate.CODEC.parse(placeholderOps(), JsonParser.parseString(
				"{'slot':'controlify:self','entity':{'slots':{'not_a_slot':{}}}}")).isError());
	}

	@Test
	void tridentAnimationIsNotTheSpearAnimation() {
		var sink = new ContextualStateAccumulator();
		ContextualStateContributors.contributeUseAnimation(sink, new ItemStack(Items.TRIDENT));
		Map<ResourceLocation, Boolean> contributed = sink.snapshot().facts();

		assertEquals(UseAnim.SPEAR, new ItemStack(Items.TRIDENT).getUseAnimation());
		assertTrue(contributed.get(CUtil.rl("use_animation/trident")));
		assertFalse(contributed.getOrDefault(CUtil.rl("use_animation/spear"), false));
	}

	@Test
	void anInvalidEntryOnlySkipsItself() {
		JsonElement factsJson = JsonParser.parseString("""
				{
				"a:good": {"slot": "a:b", "item": {"count": 1}},
				"a:bad": {"any_of": ["a:good", {"slot": "a:b", "item": {"components": {"minecraft:damage": "x"}}}]}
				}""");
		var factsResult = FactDefinition.LIST_CODEC.parse(placeholderOps(), factsJson);
		assertTrue(factsResult.error().orElseThrow().message().contains("a:good"), "the error doesn't show the entry");
		assertEquals(List.of(ResourceLocation.parse("a:good")), factsResult.getPartialOrThrow().stream().map(FactDefinition::id).toList());

		JsonElement rulesJson = JsonParser.parseString("""
				{"replace": true, "rules": [
				{"for": "a:x", "if": true, "then": "a:one"},
				{"for": "a:x", "if": {"slot": "a:b", "entity": {"flags": {"is_in_water": 3}}}, "then": "a:two"},
				{"for": "a:x", "if": true, "then": "a:three"}
				]}""");
		var rules = RuleSet.createCodec(FeedbackRule.CODEC).parse(placeholderOps(), rulesJson);
		assertTrue(rules.isError());
		assertTrue(rules.getPartialOrThrow().replace());
		assertEquals(List.of("a:one", "a:three"),
				rules.getPartialOrThrow().rules().stream().map(rule -> rule.effect().toString()).toList());
	}

	@Test
	void blocksWithUseBehaviourAreFound() {
		assertTrue(BlockUseBehaviour.hasUseBehaviour(Blocks.CHEST));
		assertTrue(BlockUseBehaviour.hasUseBehaviour(Blocks.CAULDRON));
		assertFalse(BlockUseBehaviour.hasUseBehaviour(Blocks.STONE));
	}

	private static void assertUses(String field, String value, Item item) {
		String expected = field.equals("items")
				? "{\"items\":\"" + value + "\"}"
				: "{\"" + field + "\":{\"" + value + "\":{}}}";
		assertEquals(expected, winningUseRule(new ItemStack(item)), item.toString());
	}

	/// The item predicate of the first shipped trigger effect rule that matches the item being used.
	private static String winningUseRule(ItemStack stack) {
		ContextualState state = itemState("active_item", stack);
		for (int i = 0; i < triggerRules.size(); i++) {
			if (triggerRules.get(i).matches(state)) {
				JsonObject condition = triggerRulesJson.get(i).getAsJsonObject().getAsJsonObject("if");
				return condition.get("item").toString();
			}
		}
		return "none";
	}

	private static ContextualPredicate itemPredicate(String json) {
		return resolve(ContextualPredicate.CODEC, JsonParser.parseString("{'slot':'controlify:main_hand','item':" + json + "}"));
	}

	private static boolean evaluate(String fact, ContextualState state) {
		ContextualPredicate predicate = facts.get(CUtil.rl(fact));
		if (predicate == null) {
			fail("No fact " + fact);
		}
		return evaluate(predicate, state);
	}

	/// Entity predicates measure from the client's player, which a unit test doesn't have.
	private static boolean evaluate(ContextualPredicate predicate, ContextualState state) {
		return switch (predicate) {
			case ContextualPredicate.Fact fact -> facts.containsKey(fact.fact()) && evaluate(facts.get(fact.fact()), state);
			case ContextualPredicate.Entity entity -> entity.entity().matches((Vec3) null, state.entities().get(entity.slot()));
			case ContextualPredicate.Compound compound -> compound.allOf().stream().flatMap(java.util.Collection::stream).allMatch(child -> evaluate(child, state))
					&& compound.noneOf().stream().flatMap(java.util.Collection::stream).noneMatch(child -> evaluate(child, state))
					&& (compound.anyOf().isEmpty() || compound.anyOf().get().stream().anyMatch(child -> evaluate(child, state)));
			default -> predicate.matches(state);
		};
	}

	private static ContextualState itemState(String slot, ItemStack stack) {
		var sink = new ContextualStateAccumulator();
		sink.contributeItem(CUtil.rl(slot), stack);
		return sink.snapshot();
	}

	private static ContextualState entityState(String slot, Entity entity) {
		var sink = new ContextualStateAccumulator();
		sink.contributeEntity(CUtil.rl(slot), entity);
		return sink.snapshot();
	}

	private static ContextualState blockState(BlockState state) {
		var sink = new ContextualStateAccumulator();
		sink.contributeBlock(CUtil.rl("hit_result"), new BlockInWorld(null, BlockPos.ZERO, false) {
			@Override
			public BlockState getState() {
				return state;
			}
		});
		return sink.snapshot();
	}

	/// Loads without registries and then resolves against them, like joining a world does.
	private static <T> T resolve(Codec<T> codec, JsonElement json) {
		var lookup = new PlaceholderLookupProvider(RegistryAccess.EMPTY);
		T unresolved = codec.parse(lookup.createSerializationContext(JsonOps.INSTANCE), json).getOrThrow();
		return lookup.createSwapper().swapTo(codec, unresolved, registries).getOrThrow();
	}

	private static DynamicOps<JsonElement> placeholderOps() {
		return new PlaceholderLookupProvider(RegistryAccess.EMPTY).createSerializationContext(JsonOps.INSTANCE);
	}

	private static JsonElement read(Path file) throws IOException {
		try (Reader reader = Files.newBufferedReader(file)) {
			return JsonParser.parseReader(reader);
		}
	}

	private static List<Path> roots() {
		return Stream.of(System.getProperty("controlify.test.resourceRoots").split(File.pathSeparator)).map(Path::of).toList();
	}

	private static <T> void bindTags(Registry<T> registry, ResourceManager resources) {
		TagLoader<Holder<T>> loader = new TagLoader<>(registry::getHolder, Registries.tagsDirPath(registry.key()));
		registry.bindTags(loader.loadAndBuild(resources).entrySet().stream().collect(Collectors.toMap(
				entry -> TagKey.create(registry.key(), entry.getKey()),
				entry -> List.copyOf(entry.getValue())
		)));
	}

	/// A level that can only be passed to entities. Its fields are unset, apart from being on the client.
	private static Level createLevel() throws Exception {
		Field unsafeField = Unsafe.class.getDeclaredField("theUnsafe");
		unsafeField.setAccessible(true);
		Unsafe unsafe = (Unsafe) unsafeField.get(null);
		Level level = (Level) unsafe.allocateInstance(ClientLevel.class);
		unsafe.putBoolean(level, unsafe.objectFieldOffset(Level.class.getDeclaredField("isClientSide")), true);
		return level;
	}

	private static void setSharedFlag(Entity entity, int flag) throws Exception {
		Method method = Entity.class.getDeclaredMethod("setSharedFlag", int.class, boolean.class);
		method.setAccessible(true);
		method.invoke(entity, flag, true);
	}
}
