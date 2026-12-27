package dev.undefinedsb.client.party;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class PartyMemberProfile {
	public enum Status {
		LOADING,
		READY,
		NO_API_KEY,
		KEY_INVALID,
		NOT_FOUND,
		RATE_LIMITED,
		ERROR
	}

	private final String name;
	private final String uuid;
	private final Status status;
	private final String message;
	private final long updatedAt;
	private final String selectedClass;
	private final int magicalPower;
	private final String activePet;
	private final long secrets;
	private final double cataXp;
	private final boolean inventoryAvailable;
	private final List<PartyItem> armor;
	private final List<PartyItem> equipment;
	private final List<PartyItem> inventory;
	private final List<PartyItem> wardrobe;
	private final List<PartyItem> enderChest;
	private final Set<String> itemTokens;
	private final boolean armorSwap;

	public PartyMemberProfile(
			String name,
			String uuid,
			Status status,
			String message,
			long updatedAt,
			String selectedClass,
			int magicalPower,
			String activePet,
			long secrets,
			double cataXp,
			boolean inventoryAvailable,
			List<PartyItem> armor,
			List<PartyItem> equipment,
			List<PartyItem> inventory,
			List<PartyItem> wardrobe,
			List<PartyItem> enderChest,
			boolean armorSwap
	) {
		this.name = name;
		this.uuid = uuid;
		this.status = status;
		this.message = message == null ? "" : message;
		this.updatedAt = updatedAt;
		this.selectedClass = selectedClass == null || selectedClass.isBlank() ? null : selectedClass;
		this.magicalPower = magicalPower;
		this.activePet = activePet == null || activePet.isBlank() ? null : activePet;
		this.secrets = secrets;
		this.cataXp = cataXp;
		this.inventoryAvailable = inventoryAvailable;
		this.armor = List.copyOf(armor == null ? List.of() : armor);
		this.equipment = List.copyOf(equipment == null ? List.of() : equipment);
		this.inventory = List.copyOf(inventory == null ? List.of() : inventory);
		this.wardrobe = List.copyOf(wardrobe == null ? List.of() : wardrobe);
		this.enderChest = List.copyOf(enderChest == null ? List.of() : enderChest);
		this.armorSwap = armorSwap;
		Set<String> tokens = new LinkedHashSet<>();
		collectTokens(this.armor, tokens);
		collectTokens(this.equipment, tokens);
		collectTokens(this.inventory, tokens);
		collectTokens(this.wardrobe, tokens);
		collectTokens(this.enderChest, tokens);
		this.itemTokens = Set.copyOf(tokens);
	}

	public static PartyMemberProfile pending(String name, String uuid, Status status, String message) {
		return new PartyMemberProfile(name, uuid, status, message, System.currentTimeMillis(), null, -1, null, -1, -1, false, List.of(), List.of(), List.of(), List.of(), List.of(), false);
	}

	public static PartyMemberProfile loading(String name, String uuid) {
		return new PartyMemberProfile(name, uuid, Status.LOADING, "", System.currentTimeMillis(), null, -1, null, -1, -1, false, List.of(), List.of(), List.of(), List.of(), List.of(), false);
	}

	private static void collectTokens(List<PartyItem> items, Set<String> target) {
		for (PartyItem item : items) {
			if (!item.isEmpty()) {
				target.addAll(item.tokens());
			}
		}
	}

	public String name() {
		return this.name;
	}

	public String uuid() {
		return this.uuid;
	}

	public Status status() {
		return this.status;
	}

	public String message() {
		return this.message;
	}

	public long updatedAt() {
		return this.updatedAt;
	}

	public String selectedClass() {
		return this.selectedClass;
	}

	public int magicalPower() {
		return this.magicalPower;
	}

	public String activePet() {
		return this.activePet;
	}

	public long secrets() {
		return this.secrets;
	}

	public double cataXp() {
		return this.cataXp;
	}

	public boolean inventoryAvailable() {
		return this.inventoryAvailable;
	}

	public List<PartyItem> armor() {
		return this.armor;
	}

	public List<PartyItem> equipment() {
		return this.equipment;
	}

	public List<PartyItem> inventory() {
		return this.inventory;
	}

	public List<PartyItem> wardrobe() {
		return this.wardrobe;
	}

	public List<PartyItem> enderChest() {
		return this.enderChest;
	}

	public Set<String> itemTokens() {
		return this.itemTokens;
	}

	public boolean hasArmorSwap() {
		return this.armorSwap;
	}

	public boolean isReady() {
		return this.status == Status.READY;
	}

	public boolean hasActivePet() {
		return this.activePet != null;
	}

	public boolean hasToken(String normalizedToken) {
		return this.itemTokens.contains(normalizedToken);
	}

	public boolean hasAnyToken(Collection<String> normalizedTokens) {
		for (String token : normalizedTokens) {
			if (this.itemTokens.contains(token)) {
				return true;
			}
		}

		return false;
	}

	public boolean hasAnyItemMatching(String query) {
		for (PartyItem item : this.allItems()) {
			if (!item.isEmpty() && item.matches(query)) {
				return true;
			}
		}

		return false;
	}

	public List<PartyItem> allItems() {
		List<PartyItem> all = new ArrayList<>(this.armor.size() + this.equipment.size() + this.inventory.size() + this.wardrobe.size() + this.enderChest.size());
		all.addAll(this.armor);
		all.addAll(this.equipment);
		all.addAll(this.inventory);
		all.addAll(this.wardrobe);
		all.addAll(this.enderChest);
		return all;
	}

	public PartyItem armorAt(int index) {
		return index >= 0 && index < this.armor.size() ? this.armor.get(index) : PartyItem.EMPTY;
	}

	public PartyItem equipmentAt(int index) {
		return index >= 0 && index < this.equipment.size() ? this.equipment.get(index) : PartyItem.EMPTY;
	}

	public PartyItem inventoryAt(int index) {
		return index >= 0 && index < this.inventory.size() ? this.inventory.get(index) : PartyItem.EMPTY;
	}

	public PartyItem wardrobeAt(int index) {
		return index >= 0 && index < this.wardrobe.size() ? this.wardrobe.get(index) : PartyItem.EMPTY;
	}

	public PartyItem enderChestAt(int index) {
		return index >= 0 && index < this.enderChest.size() ? this.enderChest.get(index) : PartyItem.EMPTY;
	}
}
