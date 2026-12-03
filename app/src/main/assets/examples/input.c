#include <gb/gb.h>
#include <stdio.h>

void main(void)
{
    UINT8 keys;
    DISPLAY_ON;
    SHOW_BKG;
    while (1)
    {
        keys = joypad();
        if (keys & J_A) printf("A pressed");
        if (keys & J_B) printf("B pressed");
        wait_vbl_done();
    }
}
