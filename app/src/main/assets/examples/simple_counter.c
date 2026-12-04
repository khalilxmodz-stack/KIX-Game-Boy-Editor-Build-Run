#include <gb/gb.h>
#include <stdio.h>

UINT16 counter = 0;

void main(void)
{
    DISPLAY_ON;
    SHOW_BKG;
    printf("Press A to count");
    while (1)
    {
        if (joypad() & J_A)
        {
            counter++;
            printf("Count changed");
        }
        wait_vbl_done();
    }
}
