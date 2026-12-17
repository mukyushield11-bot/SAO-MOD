package com.example.saomod.entity;

public enum KodraVariant {
    NORMAL("kodra"), EMBER("kodra_ember"), FROST("kodra_frost"), MOSS("kodra_moss"), STORM("kodra_storm");
    public final String id;
    KodraVariant(String id) { this.id = id; }
}
