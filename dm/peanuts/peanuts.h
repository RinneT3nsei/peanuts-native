// Peanuts Native, host side (Galaxy S24 Ultra single-screen build):
// per-frame tick driving frame-time recording, HUD overlay graph, and audio sync.
#ifndef PEANUTS_H
#define PEANUTS_H

// Called once per presented frame (vka_present.c / vka_guest.c).
void peanuts_tick(void);

#endif
