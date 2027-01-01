using Microsoft.Xna.Framework;
using Microsoft.Xna.Framework.Graphics;
using Microsoft.Xna.Framework.Input;
using Microsoft.Xna.Framework.Input.Touch;
using System;
using System.IO;

public partial class FactoryGame : Game
{
    readonly GraphicsDeviceManager graphics;
    SpriteBatch batch;
    Texture2D atlas,font,pixel;
    Factory world;
    int tool=1,dir,sector,catalogPage;
    static readonly int[] Starts={1,13,23,33};
    static readonly string[] Pages={"ОСНОВА","ОБРАБОТКА","СБОРКА"};
    static readonly Color[] OreColor={Color.White,Color.White,new(108,255,158),new(213,148,255),Color.Orange,Color.Cyan,
        Color.Silver,Color.LightBlue,Color.Coral,Color.YellowGreen,Color.SteelBlue,Color.Tan,
        Color.Pink,Color.Salmon,Color.Orchid,Color.Turquoise,Color.Gold,Color.SpringGreen,
        Color.Khaki,Color.SkyBlue,Color.Plum,Color.Aquamarine};
    static string Formula(Factory.Recipe r)=>Factory.Goods[r.Left]+(r.Right==0?"":" + "+Factory.Goods[r.Right])+" > "+Factory.Goods[r.Output];
    static string Route(int k){
        var r=Factory.Process[k];
        var targets=Factory.Process.Where(t=>t!=null&&(t.Left==r.Output||t.Right==r.Output)).Select(t=>t.Name);
        return Formula(r)+" / "+(Factory.Stored(r.Output)?"СКЛАД ":"")+string.Join(" ",targets);
    }
    static readonly string[] minerals={"","ЖЕЛЕЗО","НИКЕЛЬ","ТИТАН"};
    void Station(int k,int x,int y,int d){
        var r=Factory.Process[k];
        Color c=OreColor[r?.Output??5];
        Tile(r?.Icon??6,x-39,y-39,78,c);
        Box(x-43,y-32,86,20,Ink);
        Text(Factory.Names[k],x,y-22,c,Math.Min(11,84/Factory.Names[k].Length));
        if(k!=12)Text(new[]{">","V","<","^"}[d],x+(int)(42*MathF.Cos(d*MathHelper.PiOver2)),y+(int)(42*MathF.Sin(d*MathHelper.PiOver2)),Gold,16);
    }
    bool menu=true,garage;
    float phase,warning,time,assembly,departure,transition;
    bool paused;
#if !ANDROID
    bool down;
#endif
    static readonly Color Ink=new(15,23,31), Panel=new(38,54,67), Gold=new(255,182,55), Mint=new(93,232,189);
    readonly string[] labels={"КАТАЛОГ","","ПОВОРОТ","СНОС","ПАУЗА","ТАНК"};
    public FactoryGame()
    {
        graphics=new GraphicsDeviceManager(this);
#if ANDROID
        var display=GraphicsAdapter.DefaultAdapter.CurrentDisplayMode;
        graphics.PreferredBackBufferWidth=Math.Max(display.Width,display.Height);
        graphics.PreferredBackBufferHeight=Math.Min(display.Width,display.Height);
        graphics.IsFullScreen=true;
        graphics.SupportedOrientations=DisplayOrientation.LandscapeLeft|DisplayOrientation.LandscapeRight;
#else
        graphics.PreferredBackBufferWidth=1920;
        graphics.PreferredBackBufferHeight=1080;
        IsMouseVisible=true;
#endif
        Deactivated+=(_,_)=>world?.Save();
        Exiting+=(_,_)=>world?.Save();
    }
    protected override void LoadContent()
    {
        batch=new(GraphicsDevice);
        Texture2D Read(string name)
        {
            using var stream=TitleContainer.OpenStream(name+".png");
            return Texture2D.FromStream(GraphicsDevice,stream);
        }
        atlas=Read("atlas"); font=Read("font");
        GenerateBelts();
        GenerateOre();
        pixel=new(GraphicsDevice,1,1);
        pixel.SetData(new[]{Color.White});
        #if !ANDROID
        if(BeltDemo){StartBeltDemo();return;}
        if(smoke){world=new Factory{Transient=true};garage=true;Shop.Add(Plan.Sample(1));OpenPlan(0);return;}
#endif
        world=Factory.Load();
    }
    Matrix Layout()
    {
        var v=GraphicsDevice.Viewport;
        float s=Math.Min(v.Width/1120f,v.Height/740f);
        return Matrix.CreateScale(s,s,1)*Matrix.CreateTranslation((v.Width-1120*s)/2,(v.Height-740*s)/2,0);
    }
    void Tap(Vector2 p)
    {
        if(departure>0 || assembly>0 || transition>0)return;
        if(garage){Press(p);return;}
        if(p.X<50 || p.X>=1070) return;
        if(p.Y>=48 && p.Y<98){
            if(menu){catalogPage=(int)(p.X-50)/340;return;}
            int tab=(int)(p.X-50)/170;
            warning=0;menu=false;
            if(tab<3){
                if(tab<world.Surveyed)sector=tab;
                else {world.Error="НАЖМИ РАЗВЕДКА СПРАВА";warning=2;}
            }
            if(tab>=3 && world.Open<3){
                int target=world.Open;
                if(world.Surveyed>world.Open && sector!=target)sector=target;
                else if(world.Explore()){sector=target;world.Save();}
                else warning=2;
            }
            return;
        }
        if(menu && p.Y>=100 && p.Y<600)
        {
            int pick=Starts[catalogPage]+(int)(p.X-50)/340+3*((int)(p.Y-100)/125);
            if(pick>=Starts[catalogPage+1])return;
            tool=pick;
            menu=false;
            warning=0;
        }
        else if(p.Y>=624 && p.Y<728)
        {
            int k=(int)(p.X-50)/170;
            if(k==0) menu=!menu;
            if(k==1) menu=false;
            if(k==2) {dir=(dir+1)%4;menu=false;}
            if(k==3) {tool=0;menu=false;}
            if(k==4) paused=!paused;
            if(k==5){garage=true;screen=0;transition=.35f;}
            warning=0;
        }
        else if(p.X>=60 && p.X<1060 && p.Y>=100 && p.Y<600)
        {
            if(sector>=world.Open)return;
            int i=(int)(p.X-60)/100+10*((int)(p.Y-100)/100);
            warning=world.Build(sector*Factory.N+i,tool,dir)?0:2;
            world.Save();
        }
    }
    protected override void Update(GameTime gt)
    {
        float dt=(float)gt.ElapsedGameTime.TotalSeconds;
        warning-=dt;
        assembly=Math.Max(0,assembly-dt);
        departure=Math.Max(0,departure-dt);
        transition=Math.Max(0,transition-dt);
        if(garage&&screen==15)CityTick(dt);else Controls();
        #if !ANDROID
        if(!smoke)
#endif
        if(garage&&screen==13)FightTick(dt);
        if(garage&&screen==6)run+=dt*Balance.Speed(Doc);
        if(!paused)
        {
            time+=dt; phase+=dt*1.6f;
            if(phase>=1)
            {
                phase--;
                
                world.Tick();
                if(world.Steps%16==0) world.Save();
            }
        }
        base.Update(gt);
    }

    void Box(int x,int y,int w,int h,Color c)=>batch.Draw(pixel,new Rectangle(x,y,w,h),c);
    void Text(string s,int x,int y,Color color,int step=19)
    {
        x-=s.Length*step/2;
        foreach(char c in s)
        {
            int n=c>=1040?c-1040+96:c-32;
            batch.Draw(font,new Rectangle(x-step/2,y-step,step*2,step*2),new Rectangle(n%16*48,n/16*40,48,40),color);
            x+=step;
        }
    }
    Rectangle Cell(int n)=>new(n%4*313+4,n/4*313+4,305,305);
    void Tile(int n,int x,int y,int size,Color tint,int rotation=0)
    {
        batch.Draw(atlas,new Rectangle(x+size/2,y+size/2,size,size),Cell(n),tint,
            rotation*MathHelper.PiOver2,new Vector2(152.5f),SpriteEffects.None,0);
    }
    void Machine(int i,int x,int y)
    {
        int k=world.Kind[i],d=world.Dir[i];
        if(k==0)return;
        bool off=k is 6 or 7 && world.Branch[i]==1;
        int curve=world.BeltCurve(i);
        if(k>=10){
            Station(k,x,y,d);
            if(k!=12){
                Box(x-28,y+15,56,19,Ink);
                Text(""+world.A[i],x-14,y+25,OreColor[Factory.Process[k].Left],13);
                if(Factory.Process[k].Right!=0)Text(""+world.B[i],x+14,y+25,OreColor[Factory.Process[k].Right],13);
            }
            return;
        }
        if(k==2)DrawBelt(x,y,d,curve);
        else Tile(k-1,x-49,y-49,98,off?Color.Gray:Color.White,Factory.Rotary(k)?d:0);
        if(!off && !paused)
        {
            float pulse=(MathF.Sin(time*8+i)+1)/2;
            if(k is 3 or 9)
            {
                Color glow=k==3?Color.Orange:Color.Cyan;
                Box(x-15,y+10,30,17,new Color(glow,(int)(pulse*145)));
                for(int n=0;n<3;n++)
                {
                    float t=(time*1.6f+n/3f)%1;
                    Box(x-12+11*n+(int)(4*MathF.Sin(time*6+n)),y+8-(int)(37*t),4,4,new Color(glow,(int)(255*(1-t))));
                }
            }
            if(k==6)
            {
                int travel=(int)(pulse*13);
                Box(x-6,y-10,12,travel+10,Color.SlateGray);
                Box(x-20,y-3+travel,40,7,Gold);
            }
            if(k==7) Box(x+18,y+11,7+(int)(5*pulse),5,Color.Cyan);
            if(k is 1 or 8 or 4)
            {
                float a=d*MathHelper.PiOver2;
                for(int n=0;n<3;n++)
                {
                    float t=(time*3+n/3f)%1;
                    int u=23+(int)(20*t),v=(n-1)*(int)(14*t);
                    Box(x+(int)(u*MathF.Cos(a)-v*MathF.Sin(a)),y+(int)(u*MathF.Sin(a)+v*MathF.Cos(a)),4,4,new Color(Gold,(int)(255*(1-t))));
                }
            }
        }
        if(off)Text("II",x,y,Gold,24);
        if(k==4)
        {
            int dx=(int)MathF.Cos(d*MathHelper.PiOver2),dy=(int)MathF.Sin(d*MathHelper.PiOver2);
            Box(x+dx*42-6,y+dy*42-6,13,13,Mint);
        }
    }
    protected override void Draw(GameTime gt)
    {
        GraphicsDevice.Clear(Ink);
        batch.Begin(blendState:BlendState.NonPremultiplied,samplerState:SamplerState.PointClamp,transformMatrix:Layout());
        if(garage){
        Text("СЛИТКИ "+world.Plates,213,28,Gold);
        Text("ШЕСТЕРНИ "+world.Gears,560,28,Color.White);
        Text("МОТОРЫ "+world.Engines,904,28,Mint);
        Garage();}
        else {
            Text("СЛ. "+world.Plates,145,24,Gold,15);
            Text("ШЕСТ. "+world.Gears,340,24,Color.White,15);
            Text("МОТ. "+world.Engines,550,24,Mint,15);
            Text("СПЛАВ "+world.Alloy,755,24,OreColor[4],15);
            Text("ШЕСТ.+ "+world.Precision,965,24,OreColor[5],15);
            if(menu)for(int j=0;j<3;j++){
                Box(50+j*340,48,332,47,j==catalogPage?Mint:Panel);
                Text(Pages[j],216+j*340,72,j==catalogPage?Ink:Color.White,16);
            }
            else {
            for(int j=0;j<3;j++){
                Box(50+j*170,48,164,47,j==sector?Mint:Panel);
                Text(j>=world.Surveyed?"?":j==0?"БАЗА":j==1?"ДОЛИНА":"ХРЕБЕТ",132+j*170,72,j==sector?Ink:Color.White,15);
            }
            Box(560,48,504,47,Panel);
            Text(world.Open==3?"ЛЕНТЫ ИДУТ ЧЕРЕЗ КРАЙ":world.Surveyed>world.Open&&sector!=world.Open?"ОСМОТРЕТЬ УЧАСТОК":world.LandPrice,812,72,Gold,16);
            }
        }
        if(!garage)
        {
        string hint=tool switch {
            0=>"СНОС ВОЗВРАЩАЕТ СТОИМОСТЬ",
            1 or 8=>"ЖЕЛЕЗО > ПЕЧЬ / НИКЕЛЬ > ТИГЕЛЬ / ТИТАН > СТАНОК",
            6=>"2 СЛИТКА > ШЕСТЕРНЯ / ПОВТОРНЫЙ ТАП = СТОП",
            7=>"ШЕСТ.+ > 2 МОТОРА ИЛИ 2 Ш. + 2 СЛ. > МОТОР",
            2=>"ЛЕНТЫ ИДУТ ЧЕРЕЗ БОКОВЫЕ ГРАНИЦЫ / ТАП ПОВОРАЧИВАЕТ",
            10=>"ЖЕЛЕЗО + НИКЕЛЬ > СПЛАВ / НА СКЛАД ИЛИ В СТАНОК",
            11=>"СПЛАВ + ТИТАН > ШЕСТЕРНЯ+ / ВЕЗИ НА СКЛАД",
            12=>"ПРИЕМ / СЛИТОК / ШЕСТ. / МОТОР / СПЛАВ / ШЕСТ.+",
            >=13=>Route(tool),
            _=>"БУР > ЛЕНТА > ПЕЧЬ / ВЫХОД ПО СТРЕЛКЕ"};
        Text(warning>0?world.Error:paused?"ПАУЗА":sector>=world.Open?"РАЗВЕДАНО / КУПИ УЧАСТОК ДЛЯ СТРОИТЕЛЬСТВА":menu?"ВЫБЕРИ МЕХАНИЗМ / ЛЕНТЫ СОЕДИНЯЮТ УЧАСТКИ ПО ГОРИЗОНТАЛИ":hint,560,611,warning>0?Color.Salmon:Mint,16);
        if(menu)
        {
            for(int k=Starts[catalogPage];k<Starts[catalogPage+1];k++)
            {
                int slot=k-Starts[catalogPage];
                int x=50+slot%3*340,y=100+slot/3*125;
                bool ok=world.Plates>=Factory.Cost[k] && world.Engines>=Factory.Motors[k];
                Box(x,y,332,119,Panel);
                Box(x,y,5,119,ok?Mint:Color.Salmon);
                var recipe=Factory.Process[k];
                if(k>=10)Tile(recipe?.Icon??6,x+13,y+4,54,OreColor[recipe?.Output??5]);else Tile(k-1,x+13,y+6,60,Color.White);
                Text(Factory.Names[k],x+197,y+34,Color.White,18);
                string line=recipe==null?descriptions[k]:Formula(recipe);
                Text(line,x+166,y+69,Mint,Math.Min(14,318/line.Length));
                string price=Factory.Cost[k]+" СЛ."+(Factory.Motors[k]>0?" + "+Factory.Motors[k]+" МОТ.":"");
                Text(price,x+166,y+99,ok?Gold:Color.Salmon,17);
            }
        }
        else for(int i=sector*Factory.N;i<(sector+1)*Factory.N;i++)
        {
            int x=60+i%10*100,y=100+i%Factory.N/10*100;
            int m=world.Deposit[i];bool ore=m>0;
            Tile(ore?10:9,x,y,98,ore?OreColor[m]:new Color(164,178,193));
            Machine(i,x+49,y+49);
            if(ore && world.Kind[i] is 0 or 1 or 8){
                Box(x+8,y+74,82,22,Ink);Text(minerals[m],x+49,y+85,OreColor[m],12);
            }
        }
        if(!menu)DrawOre();
        for(int k=0;k<6;k++)
        {
            int x=50+k*170;
            bool active=menu?k==0:tool==0?k==3:k==1;
            Box(x,624,164,104,active?Gold:k==5?new Color(28,92,87):Panel);
            Color c=active?Ink:Color.White;
            if(k is 0 or 2 or 5) Tile(k==0?15:k==2?1:14,x+55,628,54,Color.White,k==2?dir:0);
            else Text(k switch {1=>Factory.Cost[tool]+" СЛ.",3=>"X",_=>paused?">":"II"},x+82,654,c,19);
            Text(k==4 && paused?"ПУСК":k==1?Factory.Names[tool]:labels[k],x+82,700,c,k==1?Math.Min(16,156/Factory.Names[tool].Length):16);
        }
        }
        if(transition>0)
        {
            int w=(int)(560*transition/.35f);
            Box(0,0,w,740,Panel);Box(1120-w,0,w,740,Panel);
            Box(w,0,6,740,Gold);Box(1114-w,0,6,740,Gold);
        }
        batch.End();
#if !ANDROID
        if(smoke)SmokeFrame();
#endif
        base.Draw(gt);
    }
    readonly string[] descriptions={"","ДОБЫВАЕТ РУДУ","ПЕРЕНОСИТ ГРУЗ","ЖЕЛЕЗО > СЛИТОК","РУДА X2 ДО 4","ПРЯМО И НАПРАВО","2 СЛ. > ШЕСТЕРНЯ","2 Ш. + 2 СЛ. > МОТОР","ДОБЫЧА X2","ПЛАВКА X2","ЖЕЛЕЗО + НИКЕЛЬ","СПЛАВ + ТИТАН","ПРИЕМ ПРОДУКЦИИ"};
}
