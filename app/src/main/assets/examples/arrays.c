#include <gb/gb.h>

UINT8 enemy_x[4] = {20, 50, 80, 110};

void main(void)
{
    UINT8 i;
    DISPLAY_ON;
    SHOW_BKG;
    while (1)
    {
        for (i = 0; i < 4; i++)
        {
            enemy_x[i]++;
            if (enemy_x[i] > 150) enemy_x[i] = 10;
        }
        wait_vbl_done();
    }
}
