using Microsoft.Xna.Framework;
using Microsoft.Xna.Framework.Input;
using Microsoft.Xna.Framework.Input.Touch;

public partial class FactoryGame
{
    Workshop Shop=>world.Shop;
    Plan Draft;
    Plan Doc=>Draft??Shop.Current;
    Part Pick=>Doc?.Find(selected);
    int screen,selected,page,view,category,property,vertex,history,remove,returnScreen=3;
    int spacing=10,count=7;
    bool symmetry,snap=true,group,edge,points,panel=false,confirm;
    float zoom=3.1f,run;
#if ANDROID
    float pinch;
#endif
    Vector2 pan,start,origin,last;
    bool dragging,sideDrag;
    string note="",input;
    Action<string> accept;
    readonly List<(Rectangle rect,Action click)> buttons=new();
    static readonly string[] families={"ХОДОВАЯ","КОРПУС","ВНУТРИ","БАШНЯ","ОРУДИЕ","ДЕКОР"};
    static int Family(Kind k)=>k is Kind.Пулемет or Kind.Ракетница?4:k<Kind.Днище?0:k<Kind.Мотор?1:k<Kind.Погон?2:k<Kind.Ствол?3:k<Kind.Фара?4:5;
    void OpenPlan(int index){
        solid=true;Shop.Open(index);screen=3;view=0;pan=Vector2.Zero;zoom=3.1f;
        selected=Doc.Parts.FirstOrDefault()?.Id??0;property=0;page=0;points=false;world.Save();
    }
    void SelectPart(int id){
        selected=id;property=vertex=0;points=edge=false;note="";
    }
    void Change(Action<Plan,Part> edit){
        Draft??=Shop.Current.Copy();
        edit(Draft,Pick);
        // Detach mutated parts from any previously drawn geometry.
        Draft=Draft.Copy();note="";
    }
    void Cancel(){
        Draft=null;confirm=false;points=false;history=remove=0;note="";
        if(Pick==null)SelectPart(Doc.Parts.FirstOrDefault()?.Id??0);
    }
    void Apply(){
        if(Draft==null)return;
        if(!confirm&&Shop.RemoveSet(Draft,remove).Count>0){confirm=true;page=0;return;}
        if(!Shop.Commit(world,Draft,confirm,history,remove)){note="ИСПРАВЬ КОНТУР";confirm=false;return;}
        Cancel();world.Save();
    }
    void Undo(int dir){
        if(Draft!=null){Cancel();return;}
        Draft=Shop.History(dir);
        if(Draft!=null){history=dir;Apply();}
    }
    void DeletePart(){
        if(Pick==null)return;
        Change((d,p)=>{
            d.Parts.Remove(p);
            foreach(var q in d.Parts)q.Mounts.Remove(p.Id);
        });
        SelectPart(Doc.Parts.FirstOrDefault()?.Id??0);
    }
    void AddPart(Kind k,Action<Part> fit=null){
        if(fit==null&&HandDrawn(k)){BeginSketch(k);return;}
        Change((d,b)=>{
            b??=d.Parts.FirstOrDefault(q=>q.K==Kind.Днище);
            bool gun=k is Kind.Ствол or Kind.Спарка;
            bool inside=k>=Kind.Мотор&&k<=Kind.Прибор;
            if(inside&&b?.K==Kind.Крыша&&d.Find(b.Parent) is {K:Kind.Борт,Profile.Count:4} wall)
                b=d.Find(wall.Parent);
            bool root=k is Kind.Днище or Kind.Подвеска;
            if(root)b=null;
            int x=b?.X??0,y=b?.Y??0,z=b?.Z??0;
            if(inside&&b?.K==Kind.Днище&&d.Parts.Any(q=>q.Parent==b.Id&&q.K==Kind.Борт&&q.Profile.Count==4))
                z+=b.H;
            if(gun)x+=(b?.L??0)/2+12;
            if(b!=null&&!inside)z+=gun?b.H/2:b.H;
            var p=d.Add(k,x,y,z,gun?44:12,gun?2:10,6,b?.Id??0,(b?.Layer??-1)+1);
            if(k==Kind.Днище){p.L=104;p.W=54;p.H=18;p.Z=6;}
            if(k is Kind.Башня or Kind.Рубка){p.L=36;p.W=32;p.H=14;}
            if(k==Kind.Лента){
                p.Mounts=d.Parts.Where(q=>q.Wheel&&q.Parent==p.Parent).Select(q=>q.Id).ToList();
                p.L=(b?.L??96)+6;p.W=14;p.H=14;p.Z=0;p.Layer=2;
            }
            if(p.Wheel){
                p.H=p.L;p.W=8;p.Z=0;
                foreach(var belt in d.Parts.Where(q=>q.K==Kind.Лента&&q.Parent==p.Parent))belt.Mounts.Add(p.Id);
            }
            if(k is Kind.Ракетница or Kind.Пулемет or Kind.Модуль){p.L=24;p.W=14;p.H=8;}
            fit?.Invoke(p);
            if(symmetry&&y!=0&&k is not (Kind.Днище or Kind.Башня or Kind.Рубка))d.Duplicate(p,true);
            SelectPart(p.Id);
        });screen=3;panel=false;
    }
    void Move(Part p,int x,int y,int z){
        int dx=x-p.X,dy=y-p.Y,dz=z-p.Z;
        foreach(var q in Draft.Parts.Where(q=>q==p||group&&p.Group!=0&&p.Group==q.Group)){
            q.X+=dx;q.Y+=dy;q.Z+=dz;
        }
    }
    void Repeat(){
        var b=Doc.Find(Pick.Parent);
        if(b==null){note="ВЫБЕРИ ОПОРУ";return;}
        var v=Shape.Top(b);int i=vertex%v.Length;
        var a=v[i];var delta=v[(i+1)%v.Length]-a;
        Change((d,p)=>{
            for(int j=0;j<delta.Length()&&j/spacing<64;j+=spacing){
                var q=j==0?p:d.Duplicate(p,false);
                var pos=a+delta*(j/delta.Length());
                q.X=(int)pos.X;q.Y=(int)pos.Y;q.Group=p.Id;
                q.Angle=(int)MathHelper.ToDegrees(MathF.Atan2(delta.Y,delta.X));
            }
        });
    }
    void Press(Vector2 pos){
        orbit=false;foreach(var btn in buttons.AsEnumerable().Reverse())
            if(btn.rect.Contains(pos.ToPoint())){btn.click();Slide(pos.X);return;}
        if(screen==18){HullPress(pos);return;}
        if(screen==17){
            if(!palette&&pos.Y>=130&&pos.Y<=594){if(!Polyline)stroke.Clear();sketchHint="";tracing=true;Trace(pos);if(Polyline)anchor=cursor;}return;
        }
        if(screen==14){BenchPress(pos);return;}
        if(input==null&&!confirm&&solid&&screen is 3 or 4 or 5 or 6&&pos.X<Right&&pos.Y>=110&&pos.Y<550){
            if(screen==3&&BeginHandle(pos))return;
            orbit=true;start=pos;turnStart=new(yaw,elevation);return;
        }
        if(input!=null||confirm||screen!=3||pos.X<20||pos.X>Right||pos.Y<110||pos.Y>550)return;
        sideDrag=pos.Y>=395;
        var local=(pos-Center(sideDrag))/ScaleFor(sideDrag);
        if(points&&Pick!=null&&!sideDrag){
            var v=Shape.Rotate(local-Pick.Pos,-Pick.Angle);
            Change((d,p)=>{
                p.Points.Add(new(Grid(v.X),Grid(v.Y)));
                vertex=p.Points.Count-1;
            });return;
        }
        var hit=VisibleParts().Reverse().FirstOrDefault(p=>Shape.Contains(sideDrag?Shape.Side(p):Shape.Top(p),local-Offset(p,sideDrag)));
        if(hit==null)return;
        if(hit.Id!=selected)SelectPart(hit.Id);
        start=pos;origin=sideDrag?new(hit.X,-hit.Z):hit.Pos;dragging=true;
    }
    int Grid(float n)=>(int)MathF.Round(n/(snap?2:1))*(snap?2:1);
    void Drag(Vector2 pos){
        if(screen==18&&hullCorner>=0){HullDrag(pos);return;}
        if(handle>=0){DragHandle(pos);return;}
        if(tracing){Trace(pos);return;}
        if(carrying){hand=pos;return;}
        if(orbit){
            yaw=turnStart.X+(pos.X-start.X)*.012f;
            elevation=Math.Clamp(turnStart.Y-(pos.Y-start.Y)*.008f,-1.55f,1.55f);return;
        }
        if(slider!=null){Slide(pos.X);return;}
        if(!dragging||Vector2.Distance(pos,start)<3)return;
        var v=origin+(pos-start)/ScaleFor(sideDrag);
        if(snap&&!sideDrag)foreach(var q in Doc.Parts)
            if(q.Id!=selected&&Vector2.Distance(q.Pos,v)<3){v=q.Pos;break;}
        Change((d,p)=>Move(p,Grid(v.X),sideDrag?p.Y:Grid(v.Y),sideDrag?Math.Max(0,-Grid(v.Y)):p.Z));
    }
#if !ANDROID
    int wheel;
    KeyboardState previous;
#endif
    void EndDrag(Vector2 pos){
        hullCorner=-1;
        if(tracing){FinishSketch(pos);return;}
        if(carrying){carrying=false;if(pos.X<780)Place(pos);}
        if(orbit&&screen==3&&Vector2.Distance(pos,start)<7&&model.Hit(start) is int id&&id>0)SelectPart(id);
        handle=-1;orbit=dragging=false;slider=null;
    }
    void Controls(){
        var inv=Matrix.Invert(Layout());
#if ANDROID
        var touches=TouchPanel.GetState();
        if(garage&&touches.Count>=2){
            if(screen==18){hullCorner=-1;orbit=false;return;}
            if(screen==17){tracing=false;return;}
            if(screen==14){carrying=false;return;}
            handle=-1;orbit=dragging=false;slider=null;
            var a=Vector2.Transform(touches[0].Position,inv);var b=Vector2.Transform(touches[1].Position,inv);
            float distance=Vector2.Distance(a,b);
            if(pinch>1){zoom=Math.Clamp(zoom*distance/pinch,1,16);pan+=(a+b)/2-last;}
            pinch=distance;last=(a+b)/2;return;
        }
        pinch=0;
        foreach(var t in touches){
            var pos=Vector2.Transform(t.Position,inv);
            if(t.State==TouchLocationState.Pressed)Tap(pos);
            else if(t.State==TouchLocationState.Moved)Drag(pos);
            else EndDrag(pos);
        }
#else
        var m=smoke?SmokeMouse():Mouse.GetState();var pos=Vector2.Transform(m.Position.ToVector2(),inv);
        bool pressed=m.LeftButton==ButtonState.Pressed;
        if(pressed&&!down)Tap(pos);
        else if(pressed)Drag(pos);else EndDrag(pos);
        down=pressed;
        if(garage){
            if(wheel!=m.ScrollWheelValue)zoom=Math.Clamp(zoom*MathF.Pow(1.2f,(m.ScrollWheelValue-wheel)/120f),1,16);
            if(m.RightButton==ButtonState.Pressed)pan+=pos-last;
            var keys=Keyboard.GetState();
            bool Key(Keys k)=>keys.IsKeyDown(k)&&previous.IsKeyUp(k);
            if(screen==3&&!confirm&&input==null){
                if(Key(Keys.Delete))DeletePart();
                if(keys.IsKeyDown(Keys.LeftControl)||keys.IsKeyDown(Keys.RightControl)){
                    if(Key(Keys.Z))Undo(-1);
                    if(Key(Keys.Y))Undo(1);
                }
            }
            previous=keys;
        }
        last=pos;wheel=m.ScrollWheelValue;
#endif
    }
}








