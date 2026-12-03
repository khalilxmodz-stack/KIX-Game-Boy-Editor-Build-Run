#include <gb/gb.h>
#include <stdlib.h>
#include <stdio.h>

void main(void)
{
    UINT8 value = 0;
    DISPLAY_ON;
    SHOW_BKG;
    printf("Press A for random");
    while (1)
    {
        if (joypad() & J_A)
        {
            value = (UINT8)(rand() % 100);
            printf("New random value");
        }
        wait_vbl_done();
    }
}
