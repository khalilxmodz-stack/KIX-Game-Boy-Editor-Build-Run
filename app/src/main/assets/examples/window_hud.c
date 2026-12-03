#include <gb/gb.h>
#include <stdio.h>

void main(void)
{
    DISPLAY_ON;
    SHOW_BKG;
    SHOW_WIN;
    move_win(7, 120);
    printf("SCORE 000");
    while (1)
    {
        wait_vbl_done();
    }
}
