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
        if (keys & J_UP) printf("UP");
        else if (keys & J_DOWN) printf("DOWN");
        else if (keys & J_LEFT) printf("LEFT");
        else if (keys & J_RIGHT) printf("RIGHT");
        wait_vbl_done();
    }
}
