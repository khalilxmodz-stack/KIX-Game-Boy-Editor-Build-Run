#include <gb/gb.h>

/* Original Game Boy DMG sound hardware registers. */
#define REG_NR11 (*(volatile UINT8 *)0xFF11)
#define REG_NR12 (*(volatile UINT8 *)0xFF12)
#define REG_NR13 (*(volatile UINT8 *)0xFF13)
#define REG_NR14 (*(volatile UINT8 *)0xFF14)
#define REG_NR50 (*(volatile UINT8 *)0xFF24)
#define REG_NR51 (*(volatile UINT8 *)0xFF25)
#define REG_NR52 (*(volatile UINT8 *)0xFF26)

static void sound_init(void)
{
    REG_NR52 = 0x80; /* Power on the APU. */
    REG_NR50 = 0x77; /* Set left and right output volume. */
    REG_NR51 = 0x11; /* Route channel 1 to both speakers. */
}

static void sound_beep(void)
{
    REG_NR11 = 0x80; /* Duty pattern and sound length. */
    REG_NR12 = 0xF3; /* Initial volume and envelope. */
    REG_NR13 = 0x00; /* Frequency low bits. */
    REG_NR14 = 0x87; /* Trigger channel 1. */
}

void main(void)
{
    DISPLAY_ON;
    sound_init();

    while (1)
    {
        sound_beep();
        wait_vbl_done();
        wait_vbl_done();
        wait_vbl_done();
        wait_vbl_done();
    }
}
