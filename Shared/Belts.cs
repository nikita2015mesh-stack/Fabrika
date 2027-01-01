using System;
using Microsoft.Xna.Framework;
using Microsoft.Xna.Framework.Graphics;

public partial class FactoryGame
{
    Texture2D straightBelt, curvedBelt;

    void GenerateBelts()
    {
        var cell=Cell(1);
        int size=cell.Width;
        var source=new Color[size*size];
        atlas.GetData(0,cell,source,0,source.Length);
        straightBelt=Generate(false);
        curvedBelt=Generate(true);

        Texture2D Generate(bool curved)
        {
            var pixels=new Color[source.Length];
            for(int y=0;y<size;y++)
            for(int x=0;x<size;x++)
            {
                // Unwrap a quarter circle around the bottom right corner.
                float u=size-x-.5f,v=size-y-.5f;
                float along=curved?MathF.Atan2(v,u)/MathHelper.PiOver2:(x+.5f)/size;
                float radius=curved?MathF.Sqrt(u*u+v*v):v;
                // The arrow axis in the atlas is at row 161. Cut away the floor.
                int row=(int)MathF.Round(161+size*.5f-radius);
                if(row<60 || row>263)continue;
                int col=Math.Min(size-1,(int)(along*size));
                pixels[y*size+x]=source[row*size+col];
            }
            var texture=new Texture2D(GraphicsDevice,size,size);
            texture.SetData(pixels);
            return texture;
        }
    }

    void DrawBelt(int x,int y,int d,int curve)
    {
        var texture=curve==0?straightBelt:curvedBelt;
        batch.Draw(texture,new Rectangle(x+1,y+1,100,100),null,Color.White,
            d*MathHelper.PiOver2,new Vector2(texture.Width*.5f),
            curve<0?SpriteEffects.FlipVertically:SpriteEffects.None,0);
    }

    public static Vector2 BeltPosition(int d,int curve,float t)
    {
        float a=t*MathHelper.PiOver2;
        var local=curve==0?new Vector2(100*t-50,0):
            new Vector2(50*(1-MathF.Cos(a)),curve*50*(1-MathF.Sin(a)));
        return new Vector2(1)+Vector2.Transform(local,Matrix.CreateRotationZ(d*MathHelper.PiOver2));
    }
}
