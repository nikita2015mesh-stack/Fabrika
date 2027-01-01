using Microsoft.Xna.Framework;
using Microsoft.Xna.Framework.Graphics;
public partial class FactoryGame
{
    readonly Color[] scene=new Color[280*185];
    Texture2D cityTexture;
    (Vector2,Vector2) lastCamera;
    void DrawCity(){
        if(drivers[0].Life<=0||drivers[1].Life<=0){InspectDamage();DamageBadge(drivers[1-local]);return;}
        var self=drivers[local];var other=drivers[1-local];
        var f=Heading(look);var right=new Vector2(-f.Y,f.X);
        var eye=self.P;
        for(int i=0;i<55&&!Wall(eye-f*.11f);i++)eye-=f*.11f;
        const int horizon=66;
        float height=Math.Max(1,Vector2.Distance(eye,self.P)*.46f);
        if(lastCamera!=(eye,f)){
        lastCamera=(eye,f);
        for(int x=0;x<280;x++){
            var ray=f+right*((x-140)/182f);
            float z=.04f;
            while(z<74&&!Wall(eye+ray*z))z+=.35f;
            if(z>.35f){z-=.35f;while(z<74&&!Wall(eye+ray*z))z+=.045f;}
            var hit=eye+ray*z;
            bool vertical=Math.Abs(hit.X-MathF.Round(hit.X))<Math.Abs(hit.Y-MathF.Round(hit.Y));
            float u=vertical?hit.Y:hit.X;
            int id=(int)(hit.X/12)*7+(int)(hit.Y/12);
            float roof=5+id%4;
            if(hit.X<1||hit.Y<1||hit.X>=51||hit.Y>=51)roof=2;
            Color wall=(id%3) switch{0=>new Color(163,125,94),1=>new Color(160,166,153),_=>new Color(190,158,121)};
            if(vertical)wall=Color.Lerp(wall,Ink,.27f);
            var shade=Color.Lerp(wall,Ink,.5f);
            var mortar=Color.Lerp(wall,Ink,.13f);
            float fog=Math.Min(.7f,z*.012f);
            var haze=new Color(164,184,190);
            shade=Color.Lerp(shade,haze,fog);mortar=Color.Lerp(mortar,haze,fog);
            wall=Color.Lerp(wall,haze,fog);
            var glass=Color.Lerp(new Color(50,72,80),haze,fog);
            var frameColor=Color.Lerp(Ink,haze,fog);
            float aWindow=u%1.75f;
            for(int y=0;y<185;y++){
                float h=height+(horizon-y)*z/182;
                Color color;
                if(h>roof){
                    color=Color.Lerp(new Color(92,152,188),new Color(238,222,184),y/70f);
                    if(y<34&&((x+3)/28+y/6)%8==3)color=new Color(209,222,221);
                }else if(h>=0){
                    color=wall;
                    float a=aWindow,b=h%2.1f;
                    if(h>roof-.26f||h<.35f||b<.09f)color=shade;
                    else if(a>.36f&&a<1.32f&&b>.54f&&b<1.76f){
                        color=a<.45f||a>1.23f||b<.68f?frameColor:a>.8f&&a<.91f||b>1.17f&&b<1.25f?wall:glass;
                        if(b<.6f)color=Color.LightGray;
                    }else if((int)(h*16)%5==0)color=Color.Lerp(color,Ink,.13f);

                }else{
                    float dist=height*182/(y-horizon);
                    var p=eye+ray*dist;
                    float a=p.X%12,b=p.Y%12;
                    bool street=a>1&&a<4||b>1&&b<4;
                    color=street?new Color(87,92,95):new Color(139,134,123);
                    if(Math.Abs(a-2.5f)<.045f&&b%3<1.5f||Math.Abs(b-2.5f)<.045f&&a%3<1.5f)color=new Color(204,178,110);
                    if((int)(p.X*15)%6==0||(int)(p.Y*15)%6==0)color=Color.Lerp(color,Ink,.11f);
                    if(a>4&&b>4)color=Color.Lerp(color,Ink,.31f);
                }
                scene[y*280+x]=color;
            }
        }
        cityTexture??=new Texture2D(GraphicsDevice,280,185);
        cityTexture.SetData(scene);
        }
        batch.Draw(cityTexture,new Rectangle(0,0,1120,740),Color.White);
        Vector2 delta=other.P-eye;
        float depth=Vector2.Dot(delta,f);
        bool visible=ClearPath(other.P,self.P);
        void DrawTank(int i,int x,int y,int size){
            var d=drivers[i];
            float Q(float a)=>MathF.Round(Diff(a)*36)/36;
            Box(x-size/4,y+size/12,size/2,size/14,new Color(19,23,26,155));
            (i==local?model:rival).Show(this,tanks[i],new(x-size/2,y-size*9/32,size,size*9/16),
                Q(d.Hull-look-MathHelper.PiOver2),i==local?.43f:.17f,1.48f,enemy:i!=local,
                main:Q(d.Aim-d.Hull),aux:Q(d.Aux-d.Hull)+.0001f,damage:d.Wreck);
            if(d.Wreck.Effect>0&&d.Wreck.Count>0){
                var hit=d.Wreck.Impacts[d.Wreck.Count-1];
                float t=1-d.Wreck.Effect/.65f,angle=d.Hull-look-MathHelper.PiOver2;
                float scale=size*1.48f/256;
                int ox=x+(int)((hit.X*MathF.Cos(angle)-hit.Y*MathF.Sin(angle))*scale);
                int oy=y+(int)(((hit.X*MathF.Sin(angle)+hit.Y*MathF.Cos(angle))*(i==local?.42f:.17f)+22-hit.Z)*scale);
                for(int j=0;j<20;j++){
                    int r=(int)((28+j*4)*t);
                    int sx=ox+(int)(MathF.Cos(j*7)*r),sy=oy+(int)(MathF.Sin(j*7)*r*.66f-185*t+205*t*t);
                    int width=(int)((1-t)*(10+j%7))+1;
                    Box(sx,sy,width,width,j%3==0?Panel:t<.27f?Gold:t<.55f?Color.OrangeRed:Color.DarkSlateGray);
                }
            }
            if(d.Flash>0)Box(x-12,y-30,24,24,Gold);
            if(d.Extra>0&&d.Small>2.45f)Box(x+14,y-14,10,10,Color.Orange);
        }
        int aimY=340;
        if(visible&&depth>1&&ClearPath(eye,other.P)){
            int x=560+(int)(728*Vector2.Dot(delta,right)/depth);
            int y=264+(int)(728*(height-.48f)/depth);
            int size=Math.Clamp((int)(2450/depth),46,540);
            if(x>-100&&x<1220){
                DrawTank(1-local,x,y,size);
                int top=y-size/5-46;
                Box(x-84,top,168,24,Ink);Box(x-81,top+3,162*other.Life/other.Max,18,Color.IndianRed);
                Text($"{other.Life}/{other.Max}",x,top+12,Color.White,12);
                if(Math.Abs(x-560)<70)aimY=y;
            }
        }
        DrawTank(local,560,535,475);
        if(self.Wreck.Count>0){
            Box(336,626,448,35,Ink);Text(self.Wreck.Status,560,643,Gold,15);
        }
        Color cross=self.Reload>0?Gold:Mint;
        int cx=560+(int)(Math.Clamp(Diff(self.Aim-look),-.62f,.62f)*728);
        for(int i=0;i<32;i++){
            var v=Heading(i*MathHelper.TwoPi/32)*32;
            Box(cx+(int)v.X,aimY+(int)v.Y,5,5,cross);
        }
        Box(cx-3,aimY-3,7,7,Color.White);
        Box(0,0,1120,64,new Color(13,25,34,214));
        Text("< ВЫХОД",87,32,Color.White,16);
        Text(realBot?"КВАРТАЛ / БОТ":"КВАРТАЛ / СЕТЬ",560,32,Gold,17);
        Text($"{(int)elapsed/60:D2}:{(int)elapsed%60:D2}",1020,32,Mint,17);
        Box(908,80,196,196,Ink);
        for(int x=5;x<51;x+=12)for(int y=5;y<51;y+=12)Box(927+y*3,252-(x+6)*3,21,21,Panel);
        foreach(var d in drivers){
            int x=927+(int)(d.P.Y*3),y=252-(int)(d.P.X*3);
            Box(x-5,y-5,11,11,d==self?Mint:Color.Salmon);
            if(d==self)Box(x+(int)(f.Y*15)-3,y-(int)(f.X*15)-3,7,7,Gold);
        }
        for(int i=0;i<36;i++){
            var v=Heading(i*MathHelper.TwoPi/36)*104;
            Box(177+(int)v.X,553+(int)v.Y,8,8,Color.White);
        }
        Box(151+(int)(pad.X*82),527+(int)(pad.Y*82),60,60,new Color(23,39,47,204));
        Box(815,362,297,98,Ink);
        Text("< "+ammoNames[selectedAmmo]+" >",963,411,Gold,15);
        foreach(var shooter in drivers)if(shooter.MissileTime>0)
            Box(923+(int)(shooter.Missile.Y*3),248-(int)(shooter.Missile.X*3),8,8,Gold);
        if(self.MissileTime>0)Text("ПТУР / ВЕДИ ПРИЦЕЛ",560,110,Gold,16);
        DamageBadge(other);
        Box(904,511,184,120,self.Reload>0?Panel:Gold);
        Text(self.Reload>0?$"{self.Reload:F1}":"ОГОНЬ",996,570,self.Reload>0?Color.White:Ink,21);
        if(self.MachineGun)Text("ПУЛЕМЕТ",992,655,self.Burst>0?Gold:Mint,14);
        if(self.Rockets)Text(self.Salvo>0?$"РАКЕТЫ {self.Salvo:F1}":"РАКЕТЫ",992,689,self.Salvo>0?Gold:Mint,14);
        Box(332,675,456,44,Ink);Box(338,681,444*self.Life/self.Max,32,self.Hurt>0?Color.Salmon:new Color(65,154,78));
        Text($"{self.Life} / {self.Max}",560,697,Color.White,18);
        Text($"{(int)(self.Speed*3.6f)} КМ/Ч",181,698,Color.White,16);
        if(self.Life==0||other.Life==0||!realBot&&!connected){
            Box(230,280,660,115,Ink);
            Text(!realBot&&!connected?netMessage:self.Life==0?"ПОРАЖЕНИЕ":"ПОБЕДА",560,337,Gold,20);
        }
    }
}





