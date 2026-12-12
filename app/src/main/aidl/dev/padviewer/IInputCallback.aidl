package dev.padviewer;

interface IInputCallback {
    // Raw evdev events from paths[index], packed as [type, code, value] triples.
    // Each batch ends on a SYN_REPORT boundary (the SYN events themselves are left out).
    oneway void onEvents(int index, in int[] data) = 1;

    // paths[index] could not be read any more (controller unplugged or switched off).
    oneway void onGone(int index) = 2;
}
