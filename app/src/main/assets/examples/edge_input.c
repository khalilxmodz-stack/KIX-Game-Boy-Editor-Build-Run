#include <gb/gb.h>
#include <stdio.h>

void main(void)
{
    UINT8 current = 0, previous = 0;
    DISPLAY_ON;
    SHOW_BKG;
    printf("Press A once");

    while (1)
    {
        current = joypad();
        if ((current & J_A) && !(previous & J_A))
            printf("A pressed");
        previous = current;
        wait_vbl_done();
    }
}
