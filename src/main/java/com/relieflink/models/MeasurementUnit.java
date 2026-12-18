package com.relieflink.models;

public enum MeasurementUnit {
	KG(true),
	LITRE(true),
	PACKET(false),
	PIECE(false),
	KIT(false),
	BOX(false),
	UNIT(false);

	private final boolean allowsFractional;

	MeasurementUnit(boolean allowsFractional) {
		this.allowsFractional = allowsFractional;
	}

	public boolean allowsFractional() {
		return allowsFractional;
	}
}
