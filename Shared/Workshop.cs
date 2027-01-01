using System.Text.Json;
using System.Text.Json.Serialization;

[JsonSourceGenerationOptions(IncludeFields=true)]
[JsonSerializable(typeof(Workshop))]
[JsonSerializable(typeof(Part))]
internal partial class SaveJson:JsonSerializerContext {}

public class Workshop
{
    public List<Plan> Plans=new();
    public int Index;
    public Paint Scheme=new();
    [JsonIgnore] public Plan Current=>Plans.ElementAtOrDefault(Index);
    readonly Stack<Plan> undo=new(),redo=new();
    public void Open(int i){Index=i;undo.Clear();redo.Clear();}
    public void Add(Plan p){Plans.Add(p);Open(Plans.Count-1);}
    public Plan History(int direction)=> (direction<0?undo:redo).TryPeek(out var p)?p.Copy():null;
    public bool Ready(Part p)=>p!=null&&!Current.Paid.ContainsKey(p.Id)&&p.Dependencies().All(Current.Paid.ContainsKey);
    public bool Fasten(Factory f,Part p)=>Ready(p)&&Current.Work.GetValueOrDefault(p.Id)==Kit.For(p).Length&&Install(f,p);
    internal bool Install(Factory f,params Part[] row){
        if(row.Length==0||row.Distinct().Count()!=row.Length||row.Any(p=>!Current.Parts.Contains(p)||!Ready(p)))return false;
        var price=Balance.Total(row);
        if(f.Plates<price.P||f.Gears<price.G||f.Engines<price.E)return false;
        foreach(var p in row){Current.Paid.Add(p.Id,Balance.Cost(p));Current.Work.Remove(p.Id);}
        f.Plates-=price.P;f.Gears-=price.G;f.Engines-=price.E;
        return true;
    }
    public HashSet<int> RemoveSet(Plan next,int remove=0){
        var gone=new HashSet<int>();
        string Key(Part p)=>JsonSerializer.Serialize(p,SaveJson.Default.Part);
        foreach(int id in Current.Paid.Keys)
            if(id==remove||Key(Current.Find(id))!=Key(next.Find(id)))gone.Add(id);
        while(Current.Parts.Count(p=>Current.Paid.ContainsKey(p.Id)&&p.Dependencies().Any(gone.Contains)&&gone.Add(p.Id))>0){}
        return gone;
    }
    public bool Commit(Factory f,Plan next,bool confirmed=false,int history=0,int remove=0){
        if(next==null||next.Parts.Any(p=>Shape.Bad(Shape.Top(p)).Item1>=0||Shape.Area(p)<.1f))return false;
        var gone=RemoveSet(next,remove);
        if(gone.Count>0&&!confirmed)return false;
        if(remove==0){
            if(history==0)redo.Clear();
            else (history<0?undo:redo).Pop();
            (history<0?redo:undo).Push(Current.Copy());
        }
        next.Work=new();
        foreach(var (id,count) in Current.Work){
            var old=Current.Find(id);
            if(old!=null&&JsonSerializer.Serialize(old,SaveJson.Default.Part)==JsonSerializer.Serialize(next.Find(id),SaveJson.Default.Part))
                next.Work[id]=count;
        }
        next.Paid=new(Current.Paid);
        foreach(int id in gone){
            if(!next.Paid.Remove(id,out var c))continue;
            f.Plates+=c.P;f.Gears+=c.G;f.Engines+=c.E;
        }
        Plans[Index]=next;return true;
    }
    public bool Release(Factory f){
        if(Current.Parts.Any(p=>!Current.Paid.ContainsKey(p.Id))||Balance.Check(Current).Any(i=>i.Critical))return false;
        Current.Work.Clear();Current.Paid.Clear();f.Tanks++;return true;
    }
}


