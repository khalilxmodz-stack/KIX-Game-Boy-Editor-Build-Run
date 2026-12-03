#include <gb/gb.h>

UINT8 player_x = 80;
UINT8 player_y = 72;
UINT8 buttons;

void update_player(void)
{
    buttons = joypad();
    if ((buttons & J_LEFT) && player_x > 8) player_x--;
    if ((buttons & J_RIGHT) && player_x < 160) player_x++;
    if ((buttons & J_UP) && player_y > 16) player_y--;
    if ((buttons & J_DOWN) && player_y < 152) player_y++;
}

void main(void)
{
    DISPLAY_ON;
    SHOW_BKG;
    while (1)
    {
        update_player();
        wait_vbl_done();
    }
}
