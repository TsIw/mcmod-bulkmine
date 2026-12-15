package io.github.tsiw.bulkmine;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * What a tool is good for, and which tools a block lets start a bulk break.
 * A tool may hold several roles at once -- that is how paxels from other mods
 * end up mining stone and dirt in the same swing.
 *
 * <p>A role says nothing about what the swing does: that follows from the
 * block. A log is felled, a leaf clears leaves, anything else is dug as a
 * cube -- whichever of its roles the tool matched.
 */
public enum Role {
	PICKAXE,
	AXE,
	SHOVEL,
	HOE,
	SHEARS;

	public static final Set<Role> ALL = EnumSet.allOf(Role.class);

	public String serialized() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** Null rather than an exception -- callers turn this into a user-facing message. */
	public static Role byName(String name) {
		for (Role role : values()) {
			if (role.serialized().equals(name.toLowerCase(Locale.ROOT))) {
				return role;
			}
		}
		return null;
	}
}
