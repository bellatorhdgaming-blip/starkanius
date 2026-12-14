package net.starkfusion.logic;

/** One JARVIS line to show, with the number it speaks (charge, countdown step or toxicity). */
public record JarvisEvent(JarvisAlert alert, int percent) {
}
