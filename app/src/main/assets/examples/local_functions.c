#include <gb/gb.h>
#include <stdio.h>

UINT8 add_score(UINT8 value)
{
    return value + 10;
}

void show_score(UINT8 score)
{
    printf("Score updated");
}

void main(void)
{
    UINT8 score = 0;
    DISPLAY_ON;
    SHOW_BKG;
    while (1)
    {
        if (joypad() & J_A)
        {
            score = add_score(score);
            show_score(score);
        }
        wait_vbl_done();
    }
}
