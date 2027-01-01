using Microsoft.Xna.Framework;
public partial class FactoryGame
{
    void DamageBadge(Driver victim){
        if(victim.Notice<=0)return;
        int y=155+(int)(victim.Notice*38);
        Box(417,y,286,54,Ink);
        Box(417,y,5,54,Gold);
        Text(victim.LastDamage==0?"НЕ ПРОБИЛ":$"УРОН  {victim.LastDamage}",560,y+27,Gold,19);
        if(victim.Wreck.Tracks!=0)Text("ГУСЕНИЦА СБИТА",560,y+69,Color.Salmon,14);
    }
}
