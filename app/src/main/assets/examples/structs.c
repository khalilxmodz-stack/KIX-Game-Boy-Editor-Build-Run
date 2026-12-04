#include <gb/gb.h>

struct Player
{
    UINT8 x;
    UINT8 y;
    UINT8 health;
};

struct Player player;

void main(void)
{
    player.x = 80;
    player.y = 72;
    player.health = 3;
    DISPLAY_ON;
    SHOW_BKG;
    while (1)
    {
        if (joypad() & J_LEFT) player.x--;
        if (joypad() & J_RIGHT) player.x++;
        wait_vbl_done();
    }
}
