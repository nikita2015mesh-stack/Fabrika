using Microsoft.Xna.Framework;
using Microsoft.Xna.Framework.Graphics;
using Microsoft.Xna.Framework.Input;

public partial class FactoryGame
{
    bool smoke;
    int frame,benchFrames;
    readonly System.Diagnostics.Stopwatch benchClock=new();
    public void Smoke(){
        smoke=true;
        if(Environment.GetEnvironmentVariable("FABRIKA_BENCH")=="1")graphics.SynchronizeWithVerticalRetrace=false;
        graphics.PreferredBackBufferWidth=800;
        graphics.PreferredBackBufferHeight=480;
        IsFixedTimeStep=false;
    }
    MouseState SmokeMouse(){
        var v=Vector2.Transform(frame switch{
            1 or 2=>new Vector2(950,80),3=>new Vector2(1060,262),
            5=>new Vector2(910,700),7=>new Vector2(940,700),
            9=>new Vector2(940,330),_=>Vector2.Zero},Layout());
        return new((int)v.X,(int)v.Y,frame>=6?120:0,frame%2==1?ButtonState.Pressed:ButtonState.Released,0,0,0,0);
    }
    void SmokeFrame(){
        if(frame==17&&Environment.GetEnvironmentVariable("FABRIKA_BENCH")=="1"){
            if(benchFrames++==0)benchClock.Start();
            if(benchFrames<=50){look+=.012f;drivers[0].Aim=look;return;}
            Console.WriteLine($"50 frames {benchClock.ElapsedMilliseconds} ms");
            look=drivers[0].Aim=0;
        }
        if(frame is 0 or 4 or 10 or 11 or 13 or 15 or 16 or 17 or 18 or 19 or 20 or 21 or >=22){
            var v=GraphicsDevice.Viewport;
            var data=new Color[v.Width*v.Height];
            GraphicsDevice.GetBackBufferData(data);
            using var tex=new Texture2D(GraphicsDevice,v.Width,v.Height);
            tex.SetData(data);
            using var stream=File.Create(Path.Combine(AppContext.BaseDirectory,"smoke"+frame+".png"));
            tex.SaveAsPng(stream,v.Width,v.Height);
        }
        if(frame==0)SelectPart(Doc.Parts.Last().Id);
        if(frame++==10){
            if(screen!=14||Doc.Paid.Count!=0||Doc.Parts.Last().Bore!=77||zoom<=3.1f)
                throw new Exception($"UI {screen} {Doc.Paid.Count} {Doc.Parts.Last().Bore} {zoom}");
            for(int i=0;i<kit.Length;i++){
                BenchPress(new(940,150+140*Enumerable.Range(0,3).First(j=>Tray(j)==i)));
                EndDrag(Socket(kit[i]));
                if(Done!=i+1)throw new Exception("Place");
            }
            screen=12;
        }else if(frame==12){
            StartFight(true);wind=0;power[0]=82;Shoot();FightTick(.45f);
        }else if(frame==14){
            FightTick(1);FightTick(1);
            if(turn!=1||flight<=0||hp[1]>=Health(1))throw new Exception("Bot");
            StartFight(false);Shoot();FightTick(1);FightTick(1);
            if(turn!=1||flight!=0)throw new Exception("Local");
            screen=3;yaw=-.85f;zoom=3.1f;
        }else if(frame==16){
            SelectPart(Doc.Parts.First(p=>p.K==Kind.Мотор).Id);OpenBench();
            for(int i=0;i<8;i++){held=i;Place(Socket(kit[i]));}
        }else if(frame==17){
            tanks[0]=samples[2];tanks[1]=samples[0];EnterCity(true);Simulate(.02f);
        }else if(frame==18){
            cmd[0]=new(){Fire=true};
            for(int j=0;j<90;j++)Simulate(1f/60);
            if(drivers[1].Life!=drivers[1].Max-drivers[0].Damage-2)throw new Exception("City hit");
            drivers[0].P=new(14,14);drivers[1].P=new(26,26);
            int life=drivers[1].Life;
            drivers[0].Reload=drivers[0].Small=0;drivers[0].Aux=drivers[0].Aim=cmd[0].Aim=MathHelper.PiOver4;
            Simulate(.02f);
            if(drivers[1].Life!=life||ClearPath(drivers[0].P,drivers[1].P))throw new Exception("Cover");
            for(int j=0;j<800&&!ClearPath(drivers[0].P,drivers[1].P);j++)Simulate(.02f);
            if(!ClearPath(drivers[0].P,drivers[1].P))throw new Exception("Route");
            screen=3;
            world=new Factory{Transient=true,Plates=34,Gears=5,Engines=2};
            Shop.Add(Plan.Sample(0));NextPart();
            for(int j=0;j<30;j++){
                OpenBench();
                for(int i=0;i<kit.Length;i++){
                    int row=Enumerable.Range(0,Math.Min(3,kit.Length-i)).First(k=>Tray(k)==i);
                    BenchPress(new(940,150+140*row));
                    if(i%2==0){EndDrag(new(940,150+140*row));BenchPress(Socket(kit[i]));}
                    else EndDrag(Socket(kit[i]));
                    if(Done!=i+1)throw new Exception("Step "+i);
                }
                if(!Shop.Fasten(world,Pick))throw new Exception("Fasten "+j);
                NextPart();
            }
            if(!Shop.Release(world))throw new Exception("Release");
            Shop.Add(new Plan());OpenPlan(Shop.Index);AddPart(Kind.Днище);
            if(screen!=17||Doc.Parts.Count!=0)throw new Exception("Template");
            tracing=true;Trace(new(200,280));Trace(new(750,200));FinishSketch(new(800,500));
            if(screen!=17||Doc.Parts.Count!=0)throw new Exception("Open");
            stroke.Clear();sketchHint="";tracing=true;
            foreach(Vector2 pt in new Vector2[]{new(184,250),new(370,188),new(776,188),new(930,327),new(854,490),new(400,524),new(184,442)})Trace(pt);
            tracing=false;
        }else if(frame==19){
            tracing=true;FinishSketch(new(184,250));
            if(screen!=3||Pick.Points.Count!=7)throw new Exception("Sketch");
            Apply();
        }else if(frame==20){
            foreach(var kind in new[]{Kind.Башня,Kind.Пулемет,Kind.Ракетница,Kind.Лента}){
                SelectPart(1);BeginSketch(kind,false,kind==Kind.Лента?1:0);
                tracing=true;Trace(new(180,240));Trace(new(855,240));Trace(new(755,440));Trace(new(280,440));FinishSketch(new(180,240));
                if((kind==Kind.Лента?Pick.Profile:Pick.Points).Count!=4)throw new Exception("Profile");
                Apply();
            }
            var customized=Plan.Sample(1);
            customized.Add(Kind.Пулемет,4,0,38,10,5,4);
            customized.Add(Kind.Ракетница,-6,0,38,10,5,4);
            tanks[0]=customized;EnterCity(true);cmd[0]=new(){Fire=true};
            Simulate(.02f);
            if(drivers[1].Life!=drivers[1].Max-drivers[0].Damage-13)throw new Exception("Modules");
            tanks[0]=samples[0];EnterCity(true);
            var wreck=drivers[0].Wreck;
            int initial=wreck.Cells.Values.Sum(a=>a.Count);
            wreck.Strike(MathF.PI,34);
            if(wreck.Tracks!=1||wreck.Cells.Values.Sum(a=>a.Count)>=initial)throw new Exception("Track "+wreck.Tracks);
            cmd[0]=new(){Gas=1};Simulate(.04f);
            if(drivers[0].Hull>=0)throw new Exception("Drift");
            drivers[0].Life=87;look=-2.3f;wreck.Effect=.46f;
        }else if(frame==21){
            var wreck=drivers[0].Wreck;
            wreck.Strike(MathF.PI,-34);
            wreck.Strike(MathF.PI,0);
            Simulate(.03f);
            if(wreck.Tracks!=3||drivers[0].Speed!=0)throw new Exception("Stop");
            drivers[0].Life=0;inspectAngle=.86f;
        }else if(frame==22){
            EnterCity(true);
            if(drivers[0].Wreck.Count!=0)throw new Exception("Reset");
            BeginHull();
        }else if(frame==23){
            Press(new(930,690));
        }else if(frame==24){
            Press(new(535,307));Drag(new(515,292));EndDrag(new(515,292));
            if(hull.Nose!=16||hull.H!=24)throw new Exception("Side drag");
            Press(new(985,85));
        }else if(frame==25){
            Press(new(985,85));
            if(lesson.IsRunning||hull.Nose!=16)throw new Exception("Lesson");
        }else if(frame is >=26 and <=29){
            Press(new(930,690));
        }else if(frame==30){
            if(screen!=3||Doc.Parts.Count!=6)throw new Exception("Hull editor");
            Console.WriteLine("UI OK");Exit();
        }
    }
}














