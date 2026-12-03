#include <gb/gb.h>
#include <stdio.h>

UINT8 camera_x = 0;

void main(void)
{
    DISPLAY_ON;
    SHOW_BKG;
    printf("Use LEFT / RIGHT");

    while (1)
    {
        if (joypad() & J_RIGHT) camera_x++;
        if (joypad() & J_LEFT) camera_x--;
        scroll_bkg(camera_x, 0);
        wait_vbl_done();
    }
}
