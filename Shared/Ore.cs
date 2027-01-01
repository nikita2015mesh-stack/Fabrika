using Microsoft.Xna.Framework;
using Microsoft.Xna.Framework.Graphics;

public partial class FactoryGame
{
    Texture2D oreRock;

    void GenerateOre()
    {
        string[] rows={
            ".....111111...",
            "...116666541..",
            "..16555554431.",
            ".165555444331.",
            ".1555444433321",
            "15444444333321",
            "14433334333221",
            "13333323432221",
            ".123322232221.",
            "..1222222211..",
            "...1111111...."
        };
        Color[] colors={Color.Transparent,new(9,12,30),new(38,45,75),
            new(71,83,121),new(122,140,183),new(183,202,240),new(242,248,255)};
        var pixels=new Color[rows.Length*rows[0].Length];
        int n=0;
        foreach(var row in rows)
            foreach(char c in row)pixels[n++]=colors[c=='.'?0:c-'0'];
        oreRock=new Texture2D(GraphicsDevice,rows[0].Length,rows.Length);
        oreRock.SetData(pixels);
    }

    // Draw after the entire grid so adjacent tiles never cover a moving load.
    void DrawOre()
    {
        for(int i=sector*Factory.N;i<(sector+1)*Factory.N;i++)
        {
            int kind=world.Kind[i],d=world.Dir[i];
            if(world.Cargo[i]==0 || !Factory.Rotary(kind))continue;
            float t=world.Waiting[i]?1:phase;
            var pos=new Vector2(109+i%Factory.W*100,149+i%Factory.N/Factory.W*100)
                +BeltPosition(d,world.BeltCurve(i),t);
            void Rock(float x,float y,float scale,bool mirror)
            {
                var at=pos+new Vector2(x,y);
                var flip=mirror?SpriteEffects.FlipHorizontally:SpriteEffects.None;
                var origin=new Vector2(7,5);
                batch.Draw(oreRock,at+new Vector2(1,2),null,new Color(0,0,10,140),0,origin,scale,flip,0);
                batch.Draw(oreRock,at,null,OreColor[world.Material[i]],0,origin,scale,flip,0);
            }
            Rock(4,-5,1.15f,true);
            Rock(-4,1,1.45f,false);
            Rock(7,5,.85f,false);
            if(world.Cargo[i]>1)Rock(-6,8,.75f,true);
        }
    }
}
